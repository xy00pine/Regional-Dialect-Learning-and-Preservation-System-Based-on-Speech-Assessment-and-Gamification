package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.dto.PronunciationResultVO;
import com.dialect.entity.AudioTemplate;
import com.dialect.entity.DialectLessonLevel;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.PronunciationAttempt;
import com.dialect.entity.User;
import com.dialect.entity.UserLevelProgress;
import com.dialect.entity.UserSentenceProgress;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.PronunciationAttemptMapper;
import com.dialect.mapper.UserLevelProgressMapper;
import com.dialect.mapper.UserSentenceProgressMapper;
import com.dialect.service.AchievementService;
import com.dialect.service.AcousticEvaluationService;
import com.dialect.service.CheckInService;
import com.dialect.service.LevelService;
import com.dialect.service.PhonemeFeedbackService;
import com.dialect.service.PronunciationService;
import com.dialect.service.ScoreFusionService;
import com.dialect.service.StandardAudioService;
import com.dialect.service.TextAccuracyService;
import com.dialect.service.UserService;
import com.dialect.util.AudioFeatureExtractor;
import com.dialect.util.DoubaoClient;
import com.dialect.util.DeepSeekClient;
import com.dialect.util.IPAParser;
import com.dialect.util.PronunciationScoreUtil.ScoreResult;
import com.dialect.util.XunfeiIatClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class PronunciationServiceImpl implements PronunciationService {

    private final PronunciationAttemptMapper attemptMapper;
    private final UserLevelProgressMapper progressMapper;
    private final UserSentenceProgressMapper sentenceProgressMapper;
    private final DialectSentenceMapper sentenceMapper;
    private final AudioTemplateMapper audioTemplateMapper;
    private final UserService userService;
    private final LevelService levelService;
    private final StandardAudioService standardAudioService;
    private final CheckInService checkInService;
    private final XunfeiIatClient xunfeiIatClient;
    private final DoubaoClient doubaoClient;
    private final DeepSeekClient deepSeekClient;
    private final AcousticEvaluationService acousticEvaluationService;
    private final TextAccuracyService textAccuracyService;
    private final ScoreFusionService scoreFusionService;
    private final PhonemeFeedbackService phonemeFeedbackService;
    private final AchievementService achievementService;

    private final Semaphore enhancementSemaphore = new Semaphore(15);
    private final AtomicInteger semanticCounter = new AtomicInteger(0);

    private final ExecutorService evaluationExecutor = new ThreadPoolExecutor(
        16, 64, 60L, TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(2000),
        r -> {
            Thread t = new Thread(r, "eval-" + System.currentTimeMillis() % 10000);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        },
        (r, executor) -> {
            log.warn("Evaluation queue full, discarding task to protect Tomcat threads");
        }
    );

    @javax.annotation.PreDestroy
    public void shutdown() {
        evaluationExecutor.shutdown();
        try {
            if (!evaluationExecutor.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS)) {
                evaluationExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            evaluationExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @Value("${dialect.upload.audio-dir:audio}")
    private String audioDir;

    // 模块一：关卡发音评测（单模板DTW）
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PronunciationResultVO submit(Long userId, Long levelId, MultipartFile audio) throws IOException {
        User user = userService.getById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");
        DialectLessonLevel level = levelService.getById(levelId);
        if (level == null) throw new IllegalArgumentException("关卡不存在");

        String relativePath = null;
        if (audio != null && !audio.isEmpty()) {
            relativePath = saveAudio(userId, levelId, audio);
        }

        ScoreResult sr;
        if (relativePath == null) {
            sr = new ScoreResult(0, "请先录音", 0, false);
        } else {
            String userAbsPath = new java.io.File(uploadBaseDir, relativePath).getAbsolutePath();
            String standardAudioUrl = level.getStandardAudioUrl();
            if (standardAudioUrl != null && !standardAudioUrl.isEmpty()) {
                String standardAbsPath = new java.io.File(uploadBaseDir, standardAudioUrl).getAbsolutePath();
                java.io.File standardFile = new java.io.File(standardAbsPath);
                if (standardFile.exists()) {
                    sr = com.dialect.util.PronunciationScoreUtil.evaluateWithDTW(userAbsPath, standardAbsPath);
                } else {
                    sr = new ScoreResult(0, "标准音频不存在，无法评测", 0, false);
                }
            } else {
                sr = new ScoreResult(0, "该关卡暂无标准音频", 0, false);
            }
        }

        PronunciationAttempt att = new PronunciationAttempt();
        att.setUserId(userId);
        att.setLevelId(levelId);
        att.setScore(sr.getScore());
        att.setFeedback(sr.getFeedback());
        att.setCoinEarned(sr.getCoinEarned());
        att.setAudioPath(relativePath);
        att.setMatchedVariant(level.getDialect());
        attemptMapper.insert(att);

        checkInService.recordLearning(userId);

        if (sr.getCoinEarned() > 0) {
            userService.addCoin(userId, sr.getCoinEarned());
        }
        user = userService.getById(userId);

        upsertProgress(userId, levelId, sr.getScore(), sr.isPassed());

        PronunciationResultVO result = new PronunciationResultVO();
        result.setScore(sr.getScore());
        result.setFeedback(sr.getFeedback());
        result.setCoinEarned(sr.getCoinEarned());
        result.setCurrentCoin(user.getCoin());
        result.setPassed(sr.isPassed());
        result.setGrade(PronunciationResultVO.scoreToGrade(sr.getScore()));
        result.setExpEarned(PronunciationResultVO.scoreToExp(sr.getScore()));

        return result;
    }

    // 异步增强结果缓存，key=evalId
    private final java.util.concurrent.ConcurrentHashMap<String, PronunciationResultVO> enhancedResultCache = new java.util.concurrent.ConcurrentHashMap<>();

    // 模块二：例句发音评测 - 快速返回pending状态，全部异步计算（声学+流利度+讯飞+豆包）
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PronunciationResultVO submitSentenceEvaluation(Long userId, Long sentenceId, String dialect, String variant, MultipartFile audio) throws IOException {
        User user = userService.getById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");

        DialectSentence sentence = sentenceMapper.selectById(sentenceId);
        if (sentence == null) throw new IllegalArgumentException("例句不存在");

        String audioDialect = (variant != null && !variant.isEmpty()) ? variant : dialect;
        boolean hasVariant = variant != null && !variant.isEmpty();

        String evalId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        PronunciationResultVO result = new PronunciationResultVO();
        result.setEvalId(evalId);
        result.setEnhancementPending(true);
        result.setScore(0);
        result.setGrade("P");
        result.setPassed(false);
        result.setFeedback("评测中，请稍候...");

        if (audio == null || audio.isEmpty()) {
            result.setScore(0);
            result.setGrade("F");
            result.setFeedback("请先录音");
            result.setEnhancementPending(false);
            log.warn("用户未录音 - 用户:{}, 例句:{}", userId, sentenceId);
            return result;
        }

        byte[] audioBytes = audio.getBytes();
        String audioContentType = audio.getContentType();
        String audioOriginalName = audio.getOriginalFilename();

        final String finalEvalId = evalId;
        final boolean finalHasVariant = hasVariant;

        if (!enhancementSemaphore.tryAcquire()) {
            log.info("Enhancement skipped - concurrency limit reached, evalId:{}", evalId);
            result.setEnhancementPending(false);
            result.setScore(0);
            result.setGrade("P");
            result.setFeedback("系统繁忙，快速评测结果稍后可用");
            return result;
        }

        evaluationExecutor.submit(() -> {
            String userAudioPath = null;
            try {
                Path base = Paths.get(uploadBaseDir, audioDir);
                Files.createDirectories(base);
                String ext = "bin";
                if (audioOriginalName != null && audioOriginalName.contains("."))
                    ext = audioOriginalName.substring(audioOriginalName.lastIndexOf('.') + 1);
                String name = "sentence_" + userId + "_" + sentenceId + "_"
                        + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                        + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
                Path target = base.resolve(name);
                Files.write(target, audioBytes);
                userAudioPath = audioDir + "/" + name;
                log.info("异步保存音频 - evalId:{}, path:{}", finalEvalId, userAudioPath);
            } catch (Exception e) {
                log.error("异步保存音频失败 - evalId:{}: {}", finalEvalId, e.getMessage());
                PronunciationResultVO errResult = new PronunciationResultVO();
                errResult.setEvalId(finalEvalId);
                errResult.setEnhancementPending(false);
                errResult.setScore(0);
                errResult.setGrade("F");
                errResult.setFeedback("音频保存失败，请重试");
                enhancedResultCache.put(finalEvalId, errResult);
                return;
            }

            try {
                ScoreResult sr = performAcousticEvaluation(userId, sentenceId, dialect, variant, audioDialect, finalHasVariant, userAudioPath, sentence);

                int fluencyScore = 0;
                try {
                    File userFile = new File(uploadBaseDir, userAudioPath);
                    fluencyScore = AudioFeatureExtractor.calculateFluencyScore(userFile.getAbsolutePath());
                } catch (Exception e) {
                    log.warn("流利度计算失败: {}", e.getMessage());
                }

                int acousticScore = sr.getScore();
                int baseFinalScore = fluencyScore > 0
                    ? (int) Math.round(acousticScore * 0.7 + fluencyScore * 0.3)
                    : acousticScore;

                PronunciationResultVO quickResult = new PronunciationResultVO();
                quickResult.setEvalId(finalEvalId);
                quickResult.setEnhancementPending(true);
                quickResult.setScore(baseFinalScore);
                quickResult.setAcousticScore(acousticScore);
                quickResult.setMfccScore(sr.getMfccScore());
                quickResult.setF0Score(sr.getF0Score());
                quickResult.setFluencyScore(fluencyScore);
                quickResult.setGrade(scoreFusionService.determineGrade(baseFinalScore, fluencyScore, sr.getMfccScore(), sr.getF0Score()));
                quickResult.setPassed(baseFinalScore >= 55);
                quickResult.setFeedback(buildFeedback(baseFinalScore, sr.getMfccScore(), sr.getF0Score(), fluencyScore, null));
                quickResult.setReviewSuggestions(generateReviewSuggestions(sr.getMfccScore(), sr.getF0Score(), fluencyScore));

                ScoreResult baseSr = new ScoreResult(
                    baseFinalScore, sr.getFeedback(),
                    baseFinalScore >= 55 ? (baseFinalScore >= 85 ? 10 : (baseFinalScore >= 70 ? 5 : 2)) : 0,
                    baseFinalScore >= 55, sr.getMfccScore(), sr.getF0Score()
                );
                Long attemptId = saveEvaluationAndReturnId(userId, sentenceId, dialect, variant, baseSr, user, sentence, audioDialect, true);

                enhancedResultCache.put(finalEvalId, quickResult);
                while (enhancedResultCache.size() > 200) {
                    String firstKey = enhancedResultCache.keys().nextElement();
                    enhancedResultCache.remove(firstKey);
                }
                log.info("简易评测完成 - evalId:{}, 声学:{} 流利度:{} 综合:{}", finalEvalId, acousticScore, fluencyScore, baseFinalScore);

                if (baseFinalScore > 0) {
                    try {
                        PronunciationResultVO enhanced = runAsyncEnhancement(
                            userId, sentenceId, dialect, variant, userAudioPath,
                            sentence, audioDialect, user, sr, fluencyScore, attemptId
                        );
                        if (enhanced != null) {
                            enhanced.setEvalId(finalEvalId);
                            enhanced.setEnhancementPending(false);
                            enhancedResultCache.put(finalEvalId, enhanced);
                            log.info("完整评测完成 - evalId:{}, 综合分:{}", finalEvalId, enhanced.getScore());
                        }
                    } catch (Exception e) {
                        log.error("异步增强评测失败 - evalId:{}: {}", finalEvalId, e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.error("异步评测失败 - evalId:{}: {}", finalEvalId, e.getMessage());
                PronunciationResultVO errResult = new PronunciationResultVO();
                errResult.setEvalId(finalEvalId);
                errResult.setEnhancementPending(false);
                errResult.setScore(0);
                errResult.setGrade("F");
                errResult.setFeedback("评测失败，请重试");
                enhancedResultCache.put(finalEvalId, errResult);
            } finally {
                enhancementSemaphore.release();
            }
        });

        return result;
    }

    // 获取异步增强结果（供前端轮询）
    public PronunciationResultVO getEnhancedResult(String evalId) {
        PronunciationResultVO result = enhancedResultCache.get(evalId);
        if (result != null) {
            enhancedResultCache.remove(evalId);
        }
        return result;
    }

    // 异步执行三层增强并更新数据库
    private PronunciationResultVO runAsyncEnhancement(Long userId, Long sentenceId, String dialect, String variant,
                                                       String userAudioPath, DialectSentence sentence,
                                                       String audioDialect, User user, ScoreResult sr,
                                                       int fluencyScore, Long attemptId) {
        PronunciationResultVO asyncVo = new PronunciationResultVO();

        try {
            // 先查IPA音标（音素反馈需要IPA）
            String ipaText = lookUpIpaText(sentenceId, audioDialect);

            File userFile = new File(uploadBaseDir, userAudioPath);

            String inputPath = userFile.getAbsolutePath();
            String outputPath = inputPath.replaceAll("\\.[^.]+$", "_xunfei.wav");
            String wavPath = com.dialect.util.AudioConverter.convertToWav(inputPath, outputPath);
            File wavFile = new File(wavPath);
            byte[] audioBytes = java.nio.file.Files.readAllBytes(wavFile.toPath());

            int headerSize = 44;
            byte[] pcmData;
            if (audioBytes.length > headerSize && new String(audioBytes, 0, 4, "ASCII").equals("RIFF")) {
                pcmData = new byte[audioBytes.length - headerSize];
                System.arraycopy(audioBytes, headerSize, pcmData, 0, pcmData.length);
            } else {
                pcmData = audioBytes;
            }

            java.util.concurrent.Future<String> xunfeiFuture = evaluationExecutor.submit(() -> {
                return xunfeiIatClient.recognize(pcmData);
            });

            String recognizedText = "";
            try {
                recognizedText = xunfeiFuture.get(8, java.util.concurrent.TimeUnit.SECONDS);
            } catch (java.util.concurrent.TimeoutException e) {
                log.warn("异步讯飞识别超时 - 用户:{}, 例句:{}, 降级跳过对字评测", userId, sentenceId);
                xunfeiFuture.cancel(true);
            } catch (java.util.concurrent.ExecutionException e) {
                log.warn("异步讯飞识别执行异常: {}, 降级跳过对字评测", e.getCause() != null ? e.getCause().getMessage() : e.getMessage());
            } catch (Exception e) {
                log.warn("异步讯飞识别失败: {}, 降级跳过对字评测", e.getMessage());
            }

            asyncVo.setRecognizedText(recognizedText);

            boolean hasValidText = recognizedText != null && !recognizedText.trim().isEmpty();
            int acousticScore = sr.getScore();
            int finalScore;

            if (!hasValidText) {
                finalScore = fluencyScore > 0
                    ? (int) Math.round(acousticScore * 0.7 + fluencyScore * 0.3)
                    : acousticScore;
            } else {
                String dialectTextTarget = getDialectText(sentenceId, audioDialect);
                if (dialectTextTarget == null || dialectTextTarget.isEmpty()) {
                    dialectTextTarget = sentence.getSentenceTitle();
                }

                int textAccuracy = textAccuracyService.calculateTextAccuracy(recognizedText, dialectTextTarget);
                asyncVo.setTextAccuracyScore(textAccuracy);

                DoubaoClient.SemanticResult semanticResult;
                try {
                    String dialectName = AcousticEvaluationServiceImpl.getVariantDisplayName(audioDialect);
                    int semanticSlot = semanticCounter.getAndIncrement() % 3;
                    if (semanticSlot == 0) {
                        log.info("Semantic analysis: Doubao model1 (slot 0)");
                        semanticResult = doubaoClient.analyzeSemantic(recognizedText, sentence.getSentenceTitle(), dialectName);
                    } else if (semanticSlot == 1) {
                        log.info("Semantic analysis: Doubao model2 (slot 1)");
                        semanticResult = doubaoClient.analyzeSemanticModel2(recognizedText, sentence.getSentenceTitle(), dialectName);
                    } else {
                        if (deepSeekClient.isConfigured()) {
                            log.info("Semantic analysis: DeepSeek (slot 2)");
                            semanticResult = deepSeekClient.analyzeSemantic(recognizedText, sentence.getSentenceTitle(), dialectName);
                        } else {
                            log.info("Semantic analysis: Doubao model1 (slot 2 fallback, DeepSeek not configured)");
                            semanticResult = doubaoClient.analyzeSemantic(recognizedText, sentence.getSentenceTitle(), dialectName);
                        }
                    }
                } catch (Exception e) {
                    log.warn("Semantic analysis failed, using fallback: {}", e.getMessage());
                    semanticResult = new DoubaoClient.SemanticResult(textAccuracy >= 60 ? textAccuracy : 50, "", false);
                }
                asyncVo.setSemanticScore(semanticResult.score);
                asyncVo.setSemanticFeedback(semanticResult.feedback);
                asyncVo.setUsedDialectWord(semanticResult.isDialectWord);

                finalScore = scoreFusionService.fuseScoresWithFluency(acousticScore, textAccuracy, semanticResult, fluencyScore);
                asyncVo.setFeedback(buildFeedback(finalScore, sr.getMfccScore(), sr.getF0Score(), fluencyScore, semanticResult.feedback));

                log.info("异步三层评测完成 - 声学:{}, 对字:{}, 语义:{}, 流利度:{}, 综合:{}",
                         acousticScore, textAccuracy, semanticResult.score, fluencyScore, finalScore);
            }

            // 填充分数维度
            asyncVo.setAcousticScore(acousticScore);
            asyncVo.setMfccScore(sr.getMfccScore());
            asyncVo.setF0Score(sr.getF0Score());
            asyncVo.setFluencyScore(fluencyScore);
            asyncVo.setScore(finalScore);
            asyncVo.setGrade(scoreFusionService.determineGrade(finalScore, fluencyScore, sr.getMfccScore(), sr.getF0Score()));
            asyncVo.setPassed(finalScore >= 55);
            asyncVo.setReviewSuggestions(generateReviewSuggestions(sr.getMfccScore(), sr.getF0Score(), fluencyScore));
            asyncVo.setDialectFeature(IPAParser.getDialectFeature((audioDialect != null && !audioDialect.isEmpty() ? audioDialect : "henan").split("_")[0]));

            if (asyncVo.getFeedback() == null || asyncVo.getFeedback().isEmpty()) {
                asyncVo.setFeedback(buildFeedback(finalScore, sr.getMfccScore(), sr.getF0Score(), fluencyScore, null));
            }

            // IPA音标 + 音素反馈（音调建议）
            asyncVo.setIpaText(ipaText);
            if (ipaText != null && sr.getScore() > 0) {
                asyncVo.setPhonemeFeedbacks(phonemeFeedbackService.generateFeedbacks(ipaText, sr.getScore(), sr.getMfccScore(), sr.getF0Score()));
                int ipaScore = calculateIpaScore(asyncVo.getPhonemeFeedbacks(), ipaText);
                asyncVo.setIpaScore(ipaScore);
            }

            // 方言币 + 经验
            int coin = finalScore >= 55 ? (finalScore >= 85 ? 10 : (finalScore >= 70 ? 5 : 2)) : 0;
            asyncVo.setCoinEarned(coin);
            asyncVo.setCurrentCoin(user.getCoin());
            asyncVo.setExpEarned(PronunciationResultVO.scoreToExp(finalScore));

            // 历史最高分和评测次数
            Map<String, Object> bestInfo = attemptMapper.findBestScoreAndCount(userId, sentenceId);
            if (bestInfo != null) {
                asyncVo.setAttemptCount(((Number) bestInfo.get("attempt_count")).intValue());
                asyncVo.setBestScore(((Number) bestInfo.get("best_score")).intValue());
            }

            updateAttemptScore(attemptId, finalScore, sr.getMfccScore(), sr.getF0Score());
            return asyncVo;
        } catch (Exception e) {
            log.warn("异步评测失败: {}", e.getMessage());
            int acousticScore = sr.getScore();
            int finalScore = fluencyScore > 0
                ? (int) Math.round(acousticScore * 0.7 + fluencyScore * 0.3)
                : acousticScore;
            asyncVo.setAcousticScore(acousticScore);
            asyncVo.setScore(finalScore);
            asyncVo.setGrade(scoreFusionService.determineGrade(finalScore, fluencyScore, sr.getMfccScore(), sr.getF0Score()));
            asyncVo.setPassed(finalScore >= 55);
            asyncVo.setFeedback(buildFeedback(finalScore, sr.getMfccScore(), sr.getF0Score(), fluencyScore, null));
            asyncVo.setReviewSuggestions(generateReviewSuggestions(sr.getMfccScore(), sr.getF0Score(), fluencyScore));
            asyncVo.setDialectFeature(IPAParser.getDialectFeature((audioDialect != null && !audioDialect.isEmpty() ? audioDialect : "henan").split("_")[0]));
            asyncVo.setMfccScore(sr.getMfccScore());
            asyncVo.setF0Score(sr.getF0Score());
            asyncVo.setFluencyScore(fluencyScore);

            String ipaText = lookUpIpaText(sentenceId, audioDialect);
            asyncVo.setIpaText(ipaText);

            int coin = finalScore >= 55 ? (finalScore >= 85 ? 10 : (finalScore >= 70 ? 5 : 2)) : 0;
            asyncVo.setCoinEarned(coin);
            asyncVo.setCurrentCoin(user.getCoin());
            asyncVo.setExpEarned(PronunciationResultVO.scoreToExp(finalScore));

            updateAttemptScore(attemptId, finalScore, sr.getMfccScore(), sr.getF0Score());
            return asyncVo;
        }
    }

    // 查IPA音标（供异步评测和基础评测复用）
    private String lookUpIpaText(Long sentenceId, String audioDialect) {
        AudioTemplate template = audioTemplateMapper.selectOne(
            new LambdaQueryWrapper<AudioTemplate>()
                .eq(AudioTemplate::getSentenceId, sentenceId)
                .eq(AudioTemplate::getVariant, audioDialect)
                .eq(AudioTemplate::getIsPrimary, 1)
        );
        if (template == null) {
            template = audioTemplateMapper.selectOne(
                new LambdaQueryWrapper<AudioTemplate>()
                    .eq(AudioTemplate::getSentenceId, sentenceId)
                    .eq(AudioTemplate::getVariant, audioDialect)
                    .last("LIMIT 1")
            );
        }
        if (template != null && template.getIpaText() != null && !template.getIpaText().isEmpty()) {
            return template.getIpaText();
        }
        return null;
    }

    // 异步完成后更新评测记录的分数
    private void updateAttemptScore(Long attemptId, int newScore, int mfccScore, int f0Score) {
        if (attemptId == null) return;
        try {
            PronunciationAttempt attempt = attemptMapper.selectById(attemptId);
            if (attempt != null) {
                attempt.setScore(newScore);
                attempt.setMfccScore(mfccScore);
                attempt.setF0Score(f0Score);
                attemptMapper.updateById(attempt);
            }
        } catch (Exception e) {
            log.warn("更新评测记录失败 - attemptId:{}: {}", attemptId, e.getMessage());
        }
    }

    // 声学评测：静音检测 -> 多模板/单模板DTW
    private ScoreResult performAcousticEvaluation(Long userId, Long sentenceId, String dialect, String variant,
                                                    String audioDialect, boolean hasVariant,
                                                    String userAudioPath, DialectSentence sentence) {
        File userFile = new File(uploadBaseDir, userAudioPath);
        String absPath = userFile.getAbsolutePath();

        // 两层静音检测
        try {
            if (AudioFeatureExtractor.isRawAudioSilent(absPath)) {
                log.warn("原始RMS检测静音 - 用户:{}, 例句:{}", userId, sentenceId);
                return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
            }
        } catch (Exception e) {
            log.warn("RMS静音检测异常，跳过: {}", e.getMessage());
        }

        try {
            if (!AudioFeatureExtractor.hasVoice(absPath)) {
                log.warn("能量检测静音 - 用户:{}, 例句:{}", userId, sentenceId);
                return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
            }
        } catch (Exception e) {
            log.warn("能量静音检测异常，跳过: {}", e.getMessage());
        }

        // 录音时长检查，太短的音频DTW没意义
        try {
            double duration = AudioFeatureExtractor.getAudioDuration(absPath);
            if (duration < 0.8) {
                log.warn("录音时长过短 - 用户:{}, 时长:{}秒, 例句:{}", userId, duration, sentenceId);
                return new ScoreResult(0, "录音时间太短（" + String.format("%.1f", duration) + "秒），请重新录制至少1秒的音频", 0, false, 0, 0);
            }
        } catch (Exception e) {
            log.warn("时长检测异常，跳过: {}", e.getMessage());
        }

        // 优先按variant查多模板，查不到再按dialect查
        List<AudioTemplate> multiTemplates = null;

        if (hasVariant) {
            multiTemplates = audioTemplateMapper.findBySentenceAndVariantAndUsage(
                sentenceId, dialect, variant, "sentence_learning");
            log.info("多模板查询(variant) - sentenceId:{}, dialect:{}, variant:{}, 模板数:{}",
                     sentenceId, dialect, variant, multiTemplates != null ? multiTemplates.size() : 0);
        }

        if (multiTemplates == null || multiTemplates.isEmpty()) {
            multiTemplates = audioTemplateMapper.findBySentenceAndDialectAndUsage(
                sentenceId, dialect, "sentence_learning");
            log.info("多模板查询(dialect) - sentenceId:{}, dialect:{}, 模板数:{}",
                     sentenceId, dialect, multiTemplates != null ? multiTemplates.size() : 0);
        }

        boolean hasMultiTemplates = multiTemplates != null && !multiTemplates.isEmpty();

        if (hasMultiTemplates) {
            ScoreResult multiSr = acousticEvaluationService.evaluateWithMultiTemplate(userId, sentenceId, absPath, multiTemplates, audioDialect, sentence.getSentenceTitle());
            return validateScoreResult(multiSr, userId, sentenceId, userAudioPath);
        }

        // 没有多模板就退回单模板
        File standardFile = standardAudioService.getStandardAudioFile(audioDialect, sentence.getSentenceTitle());
        if (standardFile == null || !standardFile.exists()) {
            log.warn("标准音频文件不存在 - 方言/变体:{}, 例句:{}", audioDialect, sentence.getSentenceTitle());
            return new ScoreResult(0, "标准音频不存在，无法评测", 0, false);
        }
        ScoreResult sr = acousticEvaluationService.evaluateSingle(absPath, standardFile.getAbsolutePath());
        log.info("模块一DTW评测完成 - 用户:{}, 例句:{}, 分数:{}", userId, sentenceId, sr.getScore());
        return validateScoreResult(sr, userId, sentenceId, userAudioPath);
    }

    // 持久化评测结果并返回attemptId，用于后续异步更新
    private Long saveEvaluationAndReturnId(Long userId, Long sentenceId, String dialect, String variant,
                                           ScoreResult sr, User user, DialectSentence sentence, String audioDialect,
                                           boolean recordLearning) {
        return saveEvaluationResults(userId, sentenceId, dialect, variant, sr, user, sentence, audioDialect, recordLearning);
    }

    // 持久化评测结果：进度更新 + 方言币 + 评测记录 + 成就触发
    private Long saveEvaluationResults(Long userId, Long sentenceId, String dialect, String variant,
                                       ScoreResult sr, User user, DialectSentence sentence, String audioDialect,
                                       boolean recordLearning) {
        upsertSentenceProgress(userId, sentenceId, dialect, variant, sr.getScore(), sr.isPassed());

        if (sr.getCoinEarned() > 0) {
            userService.addCoin(userId, sr.getCoinEarned());
        }

        PronunciationAttempt attempt = new PronunciationAttempt();
        attempt.setUserId(userId);
        attempt.setSentenceId(sentenceId);
        attempt.setScore(sr.getScore());
        attempt.setMfccScore(sr.getMfccScore());
        attempt.setF0Score(sr.getF0Score());
        attempt.setFeedback(sr.getFeedback());
        attempt.setCoinEarned(sr.getCoinEarned());
        attempt.setMode("LEARNING");
        attempt.setMatchedVariant(audioDialect);
        attemptMapper.insert(attempt);

        if (recordLearning) {
            checkInService.recordLearning(userId);
        }

        // 成就系统：分数成就 + 评测次数 + 方言变体收集
        try {
            achievementService.onScoreAchieved(userId, sr.getScore());
            achievementService.updateProgress(userId, "score_count", 1);
            if (variant != null && !variant.isEmpty()) {
                achievementService.onVariantCollected(userId, variant);
            }
        } catch (Exception e) {
            log.warn("成就触发失败: {}", e.getMessage());
        }

        return attempt.getId();
    }

    // 构建结果VO：查IPA音标 + 生成音素反馈 + 查历史最高分
    private PronunciationResultVO buildResultVO(ScoreResult sr, User user, Long userId, Long sentenceId, String audioDialect, DialectSentence sentence) {

        String ipaText = lookUpIpaText(sentenceId, audioDialect);
        List<PronunciationResultVO.PhonemeFeedback> phonemeFeedbacks = null;

        if (ipaText != null && sr.getScore() > 0) {
            phonemeFeedbacks = phonemeFeedbackService.generateFeedbacks(ipaText, sr.getScore(), sr.getMfccScore(), sr.getF0Score());
        }

        String grade = PronunciationResultVO.scoreToGrade(sr.getScore());
        int expEarned = PronunciationResultVO.scoreToExp(sr.getScore());

        PronunciationResultVO result = new PronunciationResultVO();
        result.setScore(sr.getScore());
        result.setFeedback(sr.getFeedback());
        result.setCoinEarned(sr.getCoinEarned());
        result.setCurrentCoin(user.getCoin());
        result.setPassed(sr.isPassed());
        result.setGrade(grade);
        result.setExpEarned(expEarned);
        result.setIpaText(ipaText);
        result.setPhonemeFeedbacks(phonemeFeedbacks);
        result.setMfccScore(sr.getMfccScore());
        result.setF0Score(sr.getF0Score());
        result.setDialectFeature(IPAParser.getDialectFeature((audioDialect != null && !audioDialect.isEmpty() ? audioDialect : "henan").split("_")[0]));

        // 历史最高分和评测次数
        Map<String, Object> bestInfo = attemptMapper.findBestScoreAndCount(userId, sentenceId);
        if (bestInfo != null) {
            result.setAttemptCount(((Number) bestInfo.get("attempt_count")).intValue());
            result.setBestScore(((Number) bestInfo.get("best_score")).intValue());
        }

        return result;
    }

    // 查方言变体的文本（对字评测用）
    private String getDialectText(Long sentenceId, String audioDialect) {
        try {
            AudioTemplate template = audioTemplateMapper.selectOne(
                new LambdaQueryWrapper<AudioTemplate>()
                    .eq(AudioTemplate::getSentenceId, sentenceId)
                    .eq(AudioTemplate::getVariant, audioDialect)
                    .isNotNull(AudioTemplate::getDialectText)
                    .ne(AudioTemplate::getDialectText, "")
                    .last("LIMIT 1")
            );
            if (template != null && template.getDialectText() != null && !template.getDialectText().isEmpty()) {
                log.info("获取到dialect_text - sentenceId:{}, variant:{}, text:{}", 
                         sentenceId, audioDialect, template.getDialectText().substring(0, Math.min(20, template.getDialectText().length())));
                return template.getDialectText();
            }
        } catch (Exception e) {
            log.warn("获取dialect_text失败: {}", e.getMessage());
        }
        return null;
    }

    private ScoreResult validateScoreResult(ScoreResult sr, Long userId, Long sentenceId, String userAudioPath) {
        if (sr.getScore() <= 0) return sr;
        return sr;
    }

    // 音标展示分：根据音素反馈中声调/送气/翘舌的正确率计算
    private int calculateIpaScore(List<PronunciationResultVO.PhonemeFeedback> phonemeFeedbacks, String ipaText) {
        if (phonemeFeedbacks == null || phonemeFeedbacks.isEmpty()) {
            if (ipaText != null && !ipaText.isEmpty()) return 85;
            return 0;
        }
        int total = 0;
        int correct = 0;
        for (PronunciationResultVO.PhonemeFeedback pf : phonemeFeedbacks) {
            total++;
            boolean isCorrect = Boolean.TRUE.equals(pf.getToneCorrect())
                    && Boolean.TRUE.equals(pf.getAspiratedCorrect())
                    && Boolean.TRUE.equals(pf.getRetroflexCorrect());
            if (isCorrect) correct++;
        }
        if (total == 0) return 85;
        int baseScore = (int) Math.round(100.0 * correct / total);
        return Math.max(50, Math.min(100, baseScore));
    }

    // 保存例句评测录音
    private String saveSentenceAudio(Long userId, Long sentenceId, MultipartFile file) throws IOException {
        Path base = Paths.get(uploadBaseDir, audioDir);
        Files.createDirectories(base);
        String ext = "bin";
        String fn = file.getOriginalFilename();
        if (fn != null && fn.contains(".")) ext = fn.substring(fn.lastIndexOf('.') + 1);
        String name = "sentence_" + userId + "_" + sentenceId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path target = base.resolve(name);
        Files.copy(file.getInputStream(), target);
        return audioDir + "/" + name;
    }

    // 更新或插入例句学习进度
    private void upsertSentenceProgress(Long userId, Long sentenceId, String dialect, String variant, int score, boolean passed) {
        LocalDateTime learnedAt = passed ? LocalDateTime.now() : null;
        sentenceProgressMapper.upsertProgress(userId, sentenceId, dialect, variant, score, passed ? 1 : 0, learnedAt);
    }

    // 保存关卡评测录音
    private String saveAudio(Long userId, Long levelId, MultipartFile file) throws IOException {
        Path base = Paths.get(uploadBaseDir, audioDir);
        Files.createDirectories(base);
        String ext = "bin";
        String fn = file.getOriginalFilename();
        if (fn != null && fn.contains(".")) ext = fn.substring(fn.lastIndexOf('.') + 1);
        String name = userId + "_" + levelId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path target = base.resolve(name);
        Files.copy(file.getInputStream(), target);
        return audioDir + "/" + name;
    }

    // 更新或插入关卡进度
    private void upsertProgress(Long userId, Long levelId, int score, boolean passed) {
        UserLevelProgress progress = progressMapper.selectOne(
                new LambdaQueryWrapper<UserLevelProgress>()
                        .eq(UserLevelProgress::getUserId, userId)
                        .eq(UserLevelProgress::getLevelId, levelId));
        if (progress == null) {
            progress = new UserLevelProgress();
            progress.setUserId(userId);
            progress.setLevelId(levelId);
            progress.setBestScore(score);
            progress.setPassed(passed ? 1 : 0);
            progressMapper.insert(progress);
        } else {
            if (progress.getBestScore() == null || score > progress.getBestScore()) {
                progress.setBestScore(score);
            }
            if (passed && progress.getPassed() == 0) {
                progress.setPassed(1);
            }
            progressMapper.updateById(progress);
        }
    }

    // 综合反馈文案：根据各维度分数生成针对性建议
    private String buildFeedback(int score, int mfccScore, int f0Score, int fluencyScore, String semanticFeedback) {
        StringBuilder sb = new StringBuilder();
        if (score >= 85) {
            sb.append("太地道了！发音非常标准。");
        } else if (score >= 70) {
            sb.append("不错，继续努力会更地道！");
        } else if (score >= 55) {
            sb.append("还需要多加练习。");
        } else {
            sb.append("建议多听示范音，模仿发音。");
        }

        if (mfccScore < 60) sb.append(" 发音准确度需提高。");
        else if (mfccScore < 75) sb.append(" 发音准确度还可以更好。");

        if (f0Score < 60) sb.append(" 声调需要调整。");
        else if (f0Score < 75) sb.append(" 声调基本正确，注意细节。");

        if (fluencyScore > 0 && fluencyScore < 50) sb.append(" 语速不够流畅，多跟读练习。");
        else if (fluencyScore > 0 && fluencyScore < 70) sb.append(" 流利度可以更好。");

        if (semanticFeedback != null && !semanticFeedback.isEmpty()) {
            sb.append(" ").append(semanticFeedback);
        }
        return sb.toString();
    }

    // 复习建议：根据弱项维度生成
    private List<String> generateReviewSuggestions(int mfccScore, int f0Score, int fluencyScore) {
        List<String> suggestions = new java.util.ArrayList<>();
        if (mfccScore < 60) suggestions.add("重点练习发音准确度，多听标准音频模仿");
        else if (mfccScore < 75) suggestions.add("发音准确度有提升空间，注意口型细节");

        if (f0Score < 60) suggestions.add("声调偏差较大，建议先听辨再跟读");
        else if (f0Score < 75) suggestions.add("声调基本正确，注意升降调变化");

        if (fluencyScore > 0 && fluencyScore < 50) suggestions.add("流利度不足，尝试整句连贯跟读");
        else if (fluencyScore > 0 && fluencyScore < 70) suggestions.add("流利度可提升，减少停顿和犹豫");

        if (suggestions.isEmpty()) suggestions.add("表现优秀，继续保持！");
        return suggestions;
    }
}
