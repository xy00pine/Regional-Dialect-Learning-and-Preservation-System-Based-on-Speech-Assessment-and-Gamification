package com.dialect.service.impl;

import com.dialect.entity.AudioTemplate;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.QuizRecord;
import com.dialect.entity.User;
import com.dialect.entity.UserUnlockedVariant;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.mapper.UserUnlockedVariantMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.QuizRecordMapper;
import com.dialect.service.ChallengeService;
import com.dialect.service.CosAudioService;
import com.dialect.service.DailyTaskService;
import org.springframework.transaction.annotation.Transactional;
import com.dialect.service.StandardAudioService;
import com.dialect.util.AudioFeatureExtractor;
import com.dialect.util.DTWUtil;
import com.dialect.vo.ChallengeResultVO;
import com.dialect.vo.ChallengeResultVO.VariantProbability;
import com.dialect.dto.PronunciationResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ChallengeServiceImpl implements ChallengeService {
    
    @Autowired
    private AudioTemplateMapper audioTemplateMapper;
    
    @Autowired
    private UserUnlockedVariantMapper userUnlockedVariantMapper;
    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private DailyTaskService dailyTaskService;
    
    @Autowired
    private DialectSentenceMapper sentenceMapper;
    
    @Autowired
    private StandardAudioService standardAudioService;
    
    @Autowired
    private QuizRecordMapper quizRecordMapper;

    @Autowired
    private CosAudioService cosAudioService;

    @Value("${dialect.evaluation.standard-audio-mode:cos}")
    private String audioMode;
    
    private static final int PASS_THRESHOLD = 60;
    private static final int EXCELLENT_THRESHOLD = 85;
    private static final int TOP_N_VARIANTS = 3;
    
    private String getVariantDisplayName(String variant) {
        return AcousticEvaluationServiceImpl.getVariantDisplayName(variant);
    }
    
    @Override
    public ChallengeResultVO evaluateChallenge(Long userId, Long sentenceId, String dialect, File userAudio) throws IOException, InterruptedException, UnsupportedAudioFileException {
        return evaluateWithAllVariants(userId, sentenceId, dialect, userAudio);
    }
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChallengeResultVO evaluateWithAllVariants(Long userId, Long sentenceId, String dialect, File userAudio) throws IOException, InterruptedException, UnsupportedAudioFileException {
        DialectSentence sentence = sentenceMapper.selectById(sentenceId);
        if (sentence == null) {
            log.warn("Sentence not found: {}", sentenceId);
            ChallengeResultVO result = new ChallengeResultVO();
            result.setScore(0);
            result.setFeedback("例句不存在");
            return result;
        }
        
        List<AudioTemplate> multiTemplates;
        if ("all".equals(dialect)) {
            multiTemplates = audioTemplateMapper.findBySentenceAndUsage(sentenceId, "dialect_challenge");
            log.info("方言挑战-跨方言多模板查询 - sentenceId:{}, 模板数:{}", 
                     sentenceId, multiTemplates != null ? multiTemplates.size() : 0);
        } else {
            multiTemplates = audioTemplateMapper.findBySentenceAndDialectAndUsage(
                sentenceId, dialect, "dialect_challenge");
            log.info("方言挑战-单方言多模板查询 - sentenceId:{}, dialect:{}, 模板数:{}", 
                     sentenceId, dialect, multiTemplates != null ? multiTemplates.size() : 0);
        }
        
        boolean hasMultiTemplates = multiTemplates != null && !multiTemplates.isEmpty();
        
        double[][] userMfcc = AudioFeatureExtractor.extractMFCC(userAudio.getAbsolutePath());
        double[] userF0 = AudioFeatureExtractor.extractF0(userAudio.getAbsolutePath());
        
        Map<String, VariantScoreInfo> variantScores = new HashMap<>();
        
        if (hasMultiTemplates) {
            for (AudioTemplate template : multiTemplates) {
                File templateFile = resolveTemplateFile(template.getAudioPath());
                if (templateFile == null) {
                    log.warn("多模板音频文件不存在 - 路径:{}, 说话人:{}",
                             template.getAudioPath(), template.getSpeakerName());
                    continue;
                }
                
                try {
                    double[][] templateMfcc = AudioFeatureExtractor.extractMFCC(templateFile.getAbsolutePath());
                    double[] templateF0 = AudioFeatureExtractor.extractF0(templateFile.getAbsolutePath());
                    
                    double mfccDistance = DTWUtil.calculateDTW(userMfcc, templateMfcc);
                    double f0Distance = DTWUtil.calculateF0Distance(userF0, templateF0);
                    int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);
                    int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
                    int f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
                    
                    log.info("方言挑战-多模板评测 - 模板ID:{}, 说话人:{}, 变体:{}, 得分:{}",
                             template.getId(), template.getSpeakerName(), template.getVariant(), score);
                    
                    String variantKey = template.getVariant();
                    String displayName = getVariantDisplayName(variantKey);
                    
                    updateVariantScore(variantScores, variantKey, displayName, score, mfccScore, f0Score, true);
                } catch (Exception e) {
                    log.error("方言挑战-评测模板失败 - 模板ID:{}, 错误:{}", template.getId(), e.getMessage());
                    continue;
                }
            }
        }
        
        List<AudioTemplate> allVariants;
        if ("all".equals(dialect)) {
            allVariants = audioTemplateMapper.findAllTemplates(sentenceId);
            log.info("方言挑战-跨方言官方模板查询 - sentenceId:{}, 模板数:{}", 
                     sentenceId, allVariants != null ? allVariants.size() : 0);
        } else {
            allVariants = audioTemplateMapper.findAllTemplatesByDialect(sentenceId, dialect);
            log.info("方言挑战-单方言官方模板查询 - sentenceId:{}, dialect:{}, 模板数:{}", 
                     sentenceId, dialect, allVariants != null ? allVariants.size() : 0);
        }
        
        if (allVariants != null && !allVariants.isEmpty()) {
            for (AudioTemplate template : allVariants) {
                File templateAudio = standardAudioService.getStandardAudioFile(
                    template.getVariant(), 
                    sentence.getSentenceTitle()
                );
                
                if (templateAudio == null || !templateAudio.exists()) {
                    log.warn("Template audio not found for variant: {}, sentence: {}", 
                        template.getVariant(), sentence.getSentenceTitle());
                    continue;
                }
                
                try {
                    double[][] templateMfcc = AudioFeatureExtractor.extractMFCC(templateAudio.getAbsolutePath());
                    double[] templateF0 = AudioFeatureExtractor.extractF0(templateAudio.getAbsolutePath());
                    
                    double mfccDistance = DTWUtil.calculateDTW(userMfcc, templateMfcc);
                    double f0Distance = DTWUtil.calculateF0Distance(userF0, templateF0);
                    
                    int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);
                    int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
                    int f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
                    
                    String variantKey = template.getVariant();
                    String displayName = getVariantDisplayName(variantKey);
                    
                    updateVariantScore(variantScores, variantKey, displayName, score, mfccScore, f0Score, false);
                } catch (Exception e) {
                    log.error("方言挑战-评测官方模板失败 - 变体:{}, 错误:{}", template.getVariant(), e.getMessage());
                    continue;
                }
            }
        }
        
        if (variantScores.isEmpty()) {
            log.warn("No variant templates found for sentenceId: {}", sentenceId);
            ChallengeResultVO result = new ChallengeResultVO();
            result.setScore(0);
            result.setFeedback("未找到标准音频模板");
            return result;
        }
        
        List<VariantProbability> topVariants = calculateTopProbabilities(variantScores);
        
        VariantProbability bestMatch = topVariants.get(0);
        int bestScore = bestMatch.isAuthentic() ? 
            getBestScore(variantScores.get(bestMatch.getVariant())) : 
            variantScores.get(bestMatch.getVariant()).maxScore;
        
        ChallengeResultVO result = new ChallengeResultVO();
        String grade = PronunciationResultVO.scoreToGrade(bestScore);
        result.setScore(bestScore);
        result.setGrade(grade);
        result.setMatchedVariant(bestMatch.getVariant());
        result.setMatchedVariantName(bestMatch.getVariantName());
        result.setTopVariants(topVariants);
        result.setPassed(bestScore >= PASS_THRESHOLD);
        
        VariantScoreInfo bestInfo = variantScores.get(bestMatch.getVariant());
        if (bestInfo != null) {
            result.setMfccScore(bestInfo.bestMfccScore);
            result.setF0Score(bestInfo.bestF0Score);
        }
        
        int coinEarned = 0;
        if (bestScore >= EXCELLENT_THRESHOLD) {
            coinEarned = 10;
            result.setFeedback(buildFeedback(topVariants, "太地道了！"));
        } else if (bestScore >= PASS_THRESHOLD) {
            coinEarned = 5;
            result.setFeedback(buildFeedback(topVariants, "不错！"));
        } else {
            result.setFeedback(buildFeedback(topVariants, "再试试！"));
        }
        result.setCoinEarned(coinEarned);
        
        if (bestScore >= EXCELLENT_THRESHOLD && bestMatch.getVariant() != null) {
            recordVariantUnlock(userId, bestMatch.getVariant(), bestMatch.getVariantName(), bestScore);
        }
        
        if (coinEarned > 0) {
            userMapper.addCoin(userId, coinEarned);
            User user = userMapper.selectById(userId);
            if (user != null) {
                result.setUserCoin(user.getCoin());
            }
        }
        
        int scaledScore = (int) Math.ceil(bestScore * 15.0 / 100.0);
        QuizRecord quizRecord = new QuizRecord();
        quizRecord.setUserId(userId);
        quizRecord.setQuizId(-2L);
        quizRecord.setQuizType("challenge");
        quizRecord.setScore(scaledScore);
        quizRecord.setCreatedAt(LocalDateTime.now());
        quizRecordMapper.insert(quizRecord);
        log.info("方言挑战记录已写入排行榜 - 用户:{}, 原始分数:{}, 缩放分数:{}", 
                 userId, bestScore, scaledScore);
        
        dailyTaskService.progressTask(userId, "complete_challenge", 1);
        
        return result;
    }
    
    private void updateVariantScore(Map<String, VariantScoreInfo> scores, 
                                    String variant, String displayName, 
                                    int score, int mfccScore, int f0Score, boolean isTesterTemplate) {
        VariantScoreInfo info = scores.get(variant);
        if (info == null) {
            info = new VariantScoreInfo();
            info.variant = variant;
            info.displayName = displayName;
            info.maxScore = score;
            info.hasTesterTemplate = isTesterTemplate;
            info.bestMfccScore = mfccScore;
            info.bestF0Score = f0Score;
            scores.put(variant, info);
        } else {
            if (score > info.maxScore) {
                info.maxScore = score;
                info.bestMfccScore = mfccScore;
                info.bestF0Score = f0Score;
            }
            if (isTesterTemplate) {
                info.hasTesterTemplate = true;
            }
        }
    }
    
    private List<VariantProbability> calculateTopProbabilities(Map<String, VariantScoreInfo> variantScores) {
        List<VariantScoreInfo> sortedVariants = variantScores.values().stream()
            .sorted(Comparator.comparingInt(v -> -v.maxScore))
            .collect(Collectors.toList());
        
        double sumExp = 0;
        double[] expScores = new double[sortedVariants.size()];
        
        for (int i = 0; i < sortedVariants.size(); i++) {
            expScores[i] = Math.exp(sortedVariants.get(i).maxScore / 20.0);
            sumExp += expScores[i];
        }
        
        List<VariantProbability> result = new ArrayList<>();
        int count = Math.min(TOP_N_VARIANTS, sortedVariants.size());
        
        for (int i = 0; i < count; i++) {
            VariantScoreInfo info = sortedVariants.get(i);
            int probability = (int) Math.round(expScores[i] / sumExp * 100);
            
            boolean isAuthentic = probability >= 80 && info.hasTesterTemplate;
            
            result.add(new VariantProbability(
                info.variant,
                info.displayName,
                probability,
                isAuthentic
            ));
        }
        
        adjustProbabilities(result);
        
        return result;
    }
    
    private void adjustProbabilities(List<VariantProbability> variants) {
        if (variants.isEmpty()) return;
        
        int total = variants.stream().mapToInt(v -> v.getProbability()).sum();
        if (total != 100 && variants.size() > 0) {
            int diff = 100 - total;
            variants.get(0).setProbability(variants.get(0).getProbability() + diff);
        }
    }
    
    private int getBestScore(VariantScoreInfo info) {
        return info != null ? info.maxScore : 0;
    }
    
    private String buildFeedback(List<VariantProbability> topVariants, String prefix) {
        StringBuilder sb = new StringBuilder(prefix);
        sb.append("您的发音分析：\n");
        
        for (int i = 0; i < topVariants.size(); i++) {
            VariantProbability vp = topVariants.get(i);
            String emoji = i == 0 ? "🥇" : (i == 1 ? "🥈" : "🥉");
            String authenticTag = vp.isAuthentic() ? " (地道!)" : "";
            sb.append(String.format("%s %s %d%%%s\n", 
                emoji, vp.getVariantName(), vp.getProbability(), authenticTag));
        }
        
        return sb.toString().trim();
    }
    
    private void recordVariantUnlock(Long userId, String variant, String variantName, int score) {
        UserUnlockedVariant existing = userUnlockedVariantMapper.findByUserAndVariant(userId, variant);
        
        if (existing == null) {
            UserUnlockedVariant unlock = new UserUnlockedVariant();
            unlock.setUserId(userId);
            unlock.setVariant(variant);
            unlock.setVariantName(variantName);
            unlock.setBestScore(score);
            unlock.setUnlockCount(1);
            unlock.setFirstUnlockAt(LocalDateTime.now());
            unlock.setLastUnlockAt(LocalDateTime.now());
            userUnlockedVariantMapper.insert(unlock);
        } else {
            userUnlockedVariantMapper.updateScore(userId, variant, score);
        }
    }
    
    private File resolveTemplateFile(String audioPath) {
        if ("cos".equals(audioMode)) {
            String cosKey = convertToCosKey(audioPath);
            if (cosKey != null) {
                File cosFile = cosAudioService.downloadTestAudio(cosKey);
                if (cosFile != null) return cosFile;
            }
        }

        File file = new File(audioPath);
        if (file.exists()) return file;

        String altPath = audioPath.replace("/home/miaocongxin/tester_audio/", "/home/miaocongxin/TestAudio/");
        File altFile = new File(altPath);
        if (altFile.exists()) return altFile;

        return null;
    }

    private String convertToCosKey(String audioPath) {
        if (audioPath == null) return null;
        for (String prefix : new String[]{
            "/home/miaocongxin/TestAudio/",
            "/home/miaocongxin/tester_audio/",
            "TestAudio/"
        }) {
            if (audioPath.startsWith(prefix)) {
                return audioPath.substring(prefix.length());
            }
        }
        if (!audioPath.startsWith("/") && !audioPath.contains(":")) {
            return audioPath;
        }
        return null;
    }

    private static class VariantScoreInfo {
        String variant;
        String displayName;
        int maxScore;
        boolean hasTesterTemplate;
        int bestMfccScore;
        int bestF0Score;
    }
}
