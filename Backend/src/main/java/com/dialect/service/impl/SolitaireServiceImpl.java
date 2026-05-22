package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.dto.SolitaireQuizVO;
import com.dialect.dto.SolitaireResultVO;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.QuizRecord;
import com.dialect.entity.User;
import com.dialect.entity.UserSolitaireRecord;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.QuizRecordMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.mapper.UserSolitaireRecordMapper;
import com.dialect.service.SolitaireService;
import com.dialect.service.StandardAudioService;
import com.dialect.util.AudioConverter;
import com.dialect.util.PronunciationScoreUtil;
import com.dialect.util.PronunciationScoreUtil.ScoreResult;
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
import java.util.*;
import java.util.concurrent.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SolitaireServiceImpl implements SolitaireService {

    private final DialectSentenceMapper sentenceMapper;
    private final UserSolitaireRecordMapper recordMapper;
    private final UserMapper userMapper;
    private final StandardAudioService standardAudioService;
    private final QuizRecordMapper quizRecordMapper;
    
    private final ExecutorService evaluationExecutor = Executors.newFixedThreadPool(5);
    private static final int EVALUATION_TIMEOUT_SECONDS = 30;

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

    private static final List<String> HENAN_VARIANTS = Arrays.asList(
        "henan_luoyang", "henan_kaifeng", "henan_zhengzhou", "henan_shangqiu", "henan_lingbao"
    );
    
    private static final List<String> SICHUAN_VARIANTS = Arrays.asList(
        "sichuan_chengdu", "sichuan_leshan", "sichuan_yibin", "sichuan_zigong", "sichuan_yaan"
    );
    
    private static final Map<String, String> VARIANT_DISPLAY_MAP = new LinkedHashMap<>();
    static {
        VARIANT_DISPLAY_MAP.put("henan_luoyang", "河南洛阳话");
        VARIANT_DISPLAY_MAP.put("henan_kaifeng", "河南开封话");
        VARIANT_DISPLAY_MAP.put("henan_zhengzhou", "河南郑州话");
        VARIANT_DISPLAY_MAP.put("henan_shangqiu", "河南商丘话");
        VARIANT_DISPLAY_MAP.put("henan_lingbao", "河南灵宝话");
        VARIANT_DISPLAY_MAP.put("sichuan_chengdu", "四川成都话");
        VARIANT_DISPLAY_MAP.put("sichuan_leshan", "四川乐山话");
        VARIANT_DISPLAY_MAP.put("sichuan_yibin", "四川宜宾话");
        VARIANT_DISPLAY_MAP.put("sichuan_zigong", "四川自贡话");
        VARIANT_DISPLAY_MAP.put("sichuan_yaan", "四川雅安话");
    }
    
    private static final Map<String, String> VARIANT_TO_DIALECT_MAP = new HashMap<>();
    static {
        VARIANT_TO_DIALECT_MAP.put("henan_luoyang", "henan");
        VARIANT_TO_DIALECT_MAP.put("henan_kaifeng", "henan");
        VARIANT_TO_DIALECT_MAP.put("henan_zhengzhou", "henan");
        VARIANT_TO_DIALECT_MAP.put("henan_shangqiu", "henan");
        VARIANT_TO_DIALECT_MAP.put("henan_lingbao", "henan");
        VARIANT_TO_DIALECT_MAP.put("sichuan_chengdu", "sichuan");
        VARIANT_TO_DIALECT_MAP.put("sichuan_leshan", "sichuan");
        VARIANT_TO_DIALECT_MAP.put("sichuan_yibin", "sichuan");
        VARIANT_TO_DIALECT_MAP.put("sichuan_zigong", "sichuan");
        VARIANT_TO_DIALECT_MAP.put("sichuan_yaan", "sichuan");
    }

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @Value("${dialect.upload.audio-dir:audio}")
    private String audioDir;

    @Override
    public SolitaireQuizVO getRandomQuiz(Long userId, String dialect) {
        log.info("获取随机题目 - 用户:{}, 方言:{}", userId, dialect);
        
        List<String> availableVariants = new ArrayList<>();
        
        if (dialect == null || dialect.isEmpty() || dialect.equals("all")) {
            availableVariants.addAll(HENAN_VARIANTS);
            availableVariants.addAll(SICHUAN_VARIANTS);
        } else if (dialect.equals("henan")) {
            availableVariants.addAll(HENAN_VARIANTS);
        } else if (dialect.equals("sichuan")) {
            availableVariants.addAll(SICHUAN_VARIANTS);
        }
        
        if (availableVariants.isEmpty()) {
            log.warn("没有可用的变体");
            return null;
        }
        
        Collections.shuffle(availableVariants);
        
        for (String variant : availableVariants) {
            String variantDialect = VARIANT_TO_DIALECT_MAP.get(variant);
            
            LambdaQueryWrapper<DialectSentence> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(DialectSentence::getDialect, variantDialect);
            wrapper.orderByAsc(DialectSentence::getSortOrder);
            List<DialectSentence> sentences = sentenceMapper.selectList(wrapper);
            
            if (sentences.isEmpty()) {
                log.debug("变体 {} 没有句子", variant);
                continue;
            }
            
            Collections.shuffle(sentences);
            
            for (DialectSentence sentence : sentences) {
                boolean hasAudio = standardAudioService.existsStandardAudio(variant, sentence.getSentenceTitle());
                log.debug("检查标准音频 - 变体:{}, 句子:{}, 存在:{}", variant, sentence.getSentenceTitle(), hasAudio);
                
                if (hasAudio) {
                    Integer bestScore = 0;
                    if (userId != null) {
                        UserSolitaireRecord record = recordMapper.selectOne(
                                new LambdaQueryWrapper<UserSolitaireRecord>()
                                        .eq(UserSolitaireRecord::getUserId, userId)
                                        .eq(UserSolitaireRecord::getSentenceId, sentence.getId())
                                        .eq(UserSolitaireRecord::getVariant, variant)
                        );
                        if (record != null && record.getBestScore() != null) {
                            bestScore = record.getBestScore();
                        }
                    }
                    
                    String variantDisplay = VARIANT_DISPLAY_MAP.getOrDefault(variant, variant);
                    
                    log.info("找到题目 - 变体:{}, 句子:{}", variant, sentence.getSentenceTitle());
                    
                    return new SolitaireQuizVO(
                            sentence.getId(),
                            sentence.getSentenceTitle(),
                            null,
                            sentence.getDialect(),
                            bestScore,
                            variantDisplay,
                            variant
                    );
                }
            }
        }
        
        log.warn("未找到有标准音频的句子");
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SolitaireResultVO submit(Long userId, Long sentenceId, String dialect, MultipartFile audio) throws IOException {
        log.info("=== 开始方言接龙评测 ===");
        log.info("用户:{}, 句子ID:{}, 方言变体:{}", userId, sentenceId, dialect);
        
        User user = userMapper.selectById(userId);
        if (user == null) {
            log.error("用户不存在: {}", userId);
            throw new IllegalArgumentException("用户不存在");
        }
        
        DialectSentence sentence = sentenceMapper.selectById(sentenceId);
        if (sentence == null) {
            log.error("例句不存在: {}", sentenceId);
            throw new IllegalArgumentException("例句不存在");
        }
        
        log.info("句子标题: {}", sentence.getSentenceTitle());
        
        String variant = dialect;
        if (!variant.contains("_")) {
            variant = dialect + "_" + dialect;
        }
        
        log.info("使用的变体: {}", variant);
        
        if (audio == null || audio.isEmpty()) {
            log.error("音频文件为空");
            return createFailedResult("请先录音", 0, 1);
        }
        
        log.info("音频文件大小: {} bytes, 类型: {}", audio.getSize(), audio.getContentType());
        
        String userAudioPath = saveAudio(userId, sentenceId, audio);
        log.info("音频保存路径: {}", userAudioPath);
        
        File userAudioFile = new File(uploadBaseDir, userAudioPath);
        if (!userAudioFile.exists()) {
            log.error("音频文件保存失败: {}", userAudioFile.getAbsolutePath());
            return createFailedResult("音频文件保存失败", 0, 1);
        }
        log.info("音频文件实际路径: {}, 大小: {} bytes", userAudioFile.getAbsolutePath(), userAudioFile.length());

        ScoreResult sr;
        
        boolean hasStandardAudio = standardAudioService.existsStandardAudio(variant, sentence.getSentenceTitle());
        log.info("标准音频存在: {}", hasStandardAudio);
        
        if (!hasStandardAudio) {
            log.error("标准音频不存在 - 变体:{}, 句子:{}", variant, sentence.getSentenceTitle());
            sr = new ScoreResult(0, "标准音频不存在，无法评测", 0, false);
        } else {
            File standardFile = standardAudioService.getStandardAudioFile(variant, sentence.getSentenceTitle());
            
            if (standardFile == null || !standardFile.exists()) {
                log.error("标准音频文件对象为空 - 变体:{}", variant);
                sr = new ScoreResult(0, "标准音频文件读取失败", 0, false);
            } else {
                log.info("标准音频文件: {}, 大小: {} bytes", standardFile.getAbsolutePath(), standardFile.length());
                
                final String userAudioAbsPath = userAudioFile.getAbsolutePath();
                final String standardAudioAbsPath = standardFile.getAbsolutePath();
                
                log.info("开始DTW评测...");
                log.info("用户音频: {}", userAudioAbsPath);
                log.info("标准音频: {}", standardAudioAbsPath);
                log.info("FFmpeg可用: {}", AudioConverter.isFfmpegAvailable());
                
                Future<ScoreResult> future = null;
                try {
                    future = evaluationExecutor.submit(() -> {
                        log.info("评测线程开始执行");
                        return PronunciationScoreUtil.evaluateWithDTW(userAudioAbsPath, standardAudioAbsPath);
                    });
                    sr = future.get(EVALUATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                    log.info("评测完成 - 分数:{}, 反馈:{}", sr.getScore(), sr.getFeedback());
                } catch (TimeoutException e) {
                    if (future != null) {
                        future.cancel(true);
                    }
                    log.error("评测超时");
                    sr = new ScoreResult(0, "评测超时，请重试", 0, false);
                } catch (Exception e) {
                    log.error("评测异常: {}", e.getMessage(), e);
                    sr = new ScoreResult(0, "评测失败: " + e.getMessage(), 0, false);
                }
            }
        }

        UserSolitaireRecord record = recordMapper.selectOne(
                new LambdaQueryWrapper<UserSolitaireRecord>()
                        .eq(UserSolitaireRecord::getUserId, userId)
                        .eq(UserSolitaireRecord::getSentenceId, sentenceId)
                        .eq(UserSolitaireRecord::getVariant, variant)
        );
        
        int bestScore = sr.getScore();
        int attemptCount = 1;
        
        if (record == null) {
            record = new UserSolitaireRecord();
            record.setUserId(userId);
            record.setSentenceId(sentenceId);
            record.setDialect(VARIANT_TO_DIALECT_MAP.getOrDefault(variant, dialect));
            record.setVariant(variant);
            record.setBestScore(sr.getScore());
            record.setAttemptCount(1);
            record.setLastAttemptTime(LocalDateTime.now());
            recordMapper.insert(record);
        } else {
            attemptCount = record.getAttemptCount() + 1;
            record.setAttemptCount(attemptCount);
            record.setLastAttemptTime(LocalDateTime.now());
            if (sr.getScore() > record.getBestScore()) {
                record.setBestScore(sr.getScore());
                bestScore = sr.getScore();
            } else {
                bestScore = record.getBestScore();
            }
            recordMapper.updateById(record);
        }

        QuizRecord quizRecord = new QuizRecord();
        quizRecord.setUserId(userId);
        quizRecord.setQuizId(-1L);
        quizRecord.setQuizType("solitaire");
        int scaledScore = (int) Math.ceil(sr.getScore() * 15.0 / 100.0);
        quizRecord.setScore(scaledScore);
        quizRecord.setCreatedAt(LocalDateTime.now());
        quizRecordMapper.insert(quizRecord);
        log.info("方言接龙记录已写入排行榜 - 用户:{}, 原始分数:{}, 缩放分数:{}", userId, sr.getScore(), scaledScore);

        if (sr.getCoinEarned() > 0) {
            userMapper.addCoin(userId, sr.getCoinEarned());
        }
        
        user = userMapper.selectById(userId);
        int currentCoin = (user != null && user.getCoin() != null) ? user.getCoin() : 0;
        
        log.info("=== 方言接龙评测结束 ===");

        return new SolitaireResultVO(
                sr.getScore(),
                sr.getFeedback(),
                sr.getCoinEarned(),
                currentCoin,
                sr.isPassed(),
                bestScore,
                attemptCount
        );
    }
    
    private SolitaireResultVO createFailedResult(String feedback, int bestScore, int attemptCount) {
        return new SolitaireResultVO(0, feedback, 0, 0, false, bestScore, attemptCount);
    }

    private String saveAudio(Long userId, Long sentenceId, MultipartFile file) throws IOException {
        Path base = Paths.get(uploadBaseDir, audioDir);
        Files.createDirectories(base);
        String ext = "bin";
        String fn = file.getOriginalFilename();
        if (fn != null && fn.contains(".")) ext = fn.substring(fn.lastIndexOf('.') + 1);
        String name = "solitaire_" + userId + "_" + sentenceId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path target = base.resolve(name);
        Files.copy(file.getInputStream(), target);
        log.info("音频保存成功: {}", target.toString());
        return audioDir + "/" + name;
    }
}
