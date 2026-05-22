package com.dialect.service.impl;

import com.dialect.entity.AudioTemplate;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.service.AcousticEvaluationService;
import com.dialect.service.CosAudioService;
import com.dialect.service.StandardAudioService;
import com.dialect.util.AudioFeatureExtractor;
import com.dialect.util.DTWUtil;
import com.dialect.util.PronunciationScoreUtil;
import com.dialect.util.PronunciationScoreUtil.ScoreResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

// 声学评测服务 - 单模板/多模板DTW评测 + 加权融合
@Slf4j
@Service
@RequiredArgsConstructor
public class AcousticEvaluationServiceImpl implements AcousticEvaluationService {

    private final AudioTemplateMapper audioTemplateMapper;
    private final StandardAudioService standardAudioService;
    private final CosAudioService cosAudioService;

    @Value("${dialect.evaluation.standard-audio-mode:cos}")
    private String audioMode;

    private final ExecutorService evaluationExecutor = Executors.newFixedThreadPool(3);
    private static final int EVALUATION_TIMEOUT_SECONDS = 15;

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

    // 方言变体中文名映射
    private static final Map<String, String> VARIANT_NAME_MAP = new HashMap<>();
    static {
        VARIANT_NAME_MAP.put("henan_luoyang", "洛阳话");
        VARIANT_NAME_MAP.put("henan_kaifeng", "开封话");
        VARIANT_NAME_MAP.put("henan_zhengzhou", "郑州话");
        VARIANT_NAME_MAP.put("henan_shangqiu", "商丘话");
        VARIANT_NAME_MAP.put("henan_lingbao", "灵宝话");
        VARIANT_NAME_MAP.put("sichuan_chengdu", "成都话");
        VARIANT_NAME_MAP.put("sichuan_leshan", "乐山话");
        VARIANT_NAME_MAP.put("sichuan_yibin", "宜宾话");
        VARIANT_NAME_MAP.put("sichuan_zigong", "自贡话");
        VARIANT_NAME_MAP.put("sichuan_yaan", "雅安话");
        VARIANT_NAME_MAP.put("wuyu_shanghai", "上海话");
        VARIANT_NAME_MAP.put("yueyu_guangzhou", "广州话");
    }

    public static String getVariantDisplayName(String variant) {
        return VARIANT_NAME_MAP.getOrDefault(variant, variant);
    }

    private static String extractLanguageGroup(String variant) {
        if (variant == null) return "unknown";
        int idx = variant.indexOf('_');
        return idx > 0 ? variant.substring(0, idx) : variant;
    }

    private static final Map<String, String> DISPLAY_NAME_TO_LANG_GROUP = new HashMap<>();
    static {
        DISPLAY_NAME_TO_LANG_GROUP.put("洛阳话", "henan");
        DISPLAY_NAME_TO_LANG_GROUP.put("开封话", "henan");
        DISPLAY_NAME_TO_LANG_GROUP.put("郑州话", "henan");
        DISPLAY_NAME_TO_LANG_GROUP.put("商丘话", "henan");
        DISPLAY_NAME_TO_LANG_GROUP.put("灵宝话", "henan");
        DISPLAY_NAME_TO_LANG_GROUP.put("成都话", "sichuan");
        DISPLAY_NAME_TO_LANG_GROUP.put("乐山话", "sichuan");
        DISPLAY_NAME_TO_LANG_GROUP.put("宜宾话", "sichuan");
        DISPLAY_NAME_TO_LANG_GROUP.put("自贡话", "sichuan");
        DISPLAY_NAME_TO_LANG_GROUP.put("雅安话", "sichuan");
        DISPLAY_NAME_TO_LANG_GROUP.put("上海话", "wuyu");
        DISPLAY_NAME_TO_LANG_GROUP.put("广州话", "yueyu");
    }

    private static String extractLanguageGroupFromDisplayName(String displayName) {
        if (displayName == null) return "unknown";
        return DISPLAY_NAME_TO_LANG_GROUP.getOrDefault(displayName, "unknown");
    }

    // 单模板评测（带超时保护）
    @Override
    public ScoreResult evaluateSingle(String userAudioPath, String standardAudioPath) {
        Future<ScoreResult> future = null;
        try {
            future = evaluationExecutor.submit(() ->
                PronunciationScoreUtil.evaluateWithDTW(userAudioPath, standardAudioPath)
            );
            return future.get(EVALUATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            if (future != null) future.cancel(true);
            return new ScoreResult(0, "评测超时，请重试", 0, false);
        } catch (Exception e) {
            return new ScoreResult(0, "评测失败: " + e.getMessage(), 0, false);
        }
    }

    // 多模板评测：对每个模板做DTW，加权融合得到最终分数
    @Override
    public ScoreResult evaluateWithMultiTemplate(Long userId, Long sentenceId, String userAudioPath,
                                                   List<AudioTemplate> templates, String audioDialect,
                                                   String sentenceTitle) {
        try {
            if (AudioFeatureExtractor.isRawAudioSilent(userAudioPath)) {
                log.warn("多模板评测: 原始RMS检测静音 - 用户:{}, 例句:{}", userId, sentenceId);
                return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
            }
        } catch (Exception e) {
            log.warn("多模板静音RMS检测异常: {}", e.getMessage());
        }

        try {
            if (!AudioFeatureExtractor.hasVoice(userAudioPath)) {
                log.warn("多模板评测: 能量检测静音 - 用户:{}, 例句:{}", userId, sentenceId);
                return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
            }
        } catch (Exception e) {
            log.warn("多模板静音能量检测异常: {}", e.getMessage());
        }

        double[][] userMfcc;
        double[] userF0;
        try {
            AudioFeatureExtractor.F0ExtractionResult userResult =
                AudioFeatureExtractor.extractF0WithFrames(userAudioPath);
            userMfcc = userResult.mfccFeatures;
            userF0 = userResult.f0Features;
        } catch (Exception e) {
            log.error("提取用户音频特征失败 - 用户:{}, 例句:{}", userId, sentenceId, e);
            return new ScoreResult(0, "音频特征提取失败", 0, false, 0, 0);
        }

        if (userMfcc.length == 0) {
            return new ScoreResult(0, "未检测到有效语音，请重新录音", 0, false, 0, 0);
        }

        List<TemplateEvalResult> evalResults = new ArrayList<>();

        for (AudioTemplate template : templates) {
            File templateFile = resolveAudioFile(template.getAudioPath());
            if (templateFile == null) continue;

            try {
                AudioFeatureExtractor.F0ExtractionResult tplResult =
                    AudioFeatureExtractor.extractF0WithFrames(templateFile.getAbsolutePath());
                if (tplResult.mfccFeatures.length == 0) continue;

                double mfccDistance = DTWUtil.calculateDTW(userMfcc, tplResult.mfccFeatures);
                double f0Distance = DTWUtil.calculateF0Distance(userF0, tplResult.f0Features);
                int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);
                int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
                int f0Score;
                if (f0Distance == 0) {
                    f0Score = 50;
                } else {
                    f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
                }

                double weight = calculateTemplateWeight(template.getQualityScore(), template.getIsPrimary());

                String variantName = getVariantDisplayName(template.getVariant());
                log.debug("多模板评测(测试者) - 模板ID:{}, 变体:{}, 分数:{}, MFCC:{}, F0:{}, 权重:{}",
                         template.getId(), variantName, score, mfccScore, f0Score, String.format("%.2f", weight));

                evalResults.add(new TemplateEvalResult(score, mfccScore, f0Score, weight, variantName));
            } catch (Exception e) {
                log.error("评测模板失败 - 模板ID:{}, 错误:{}", template.getId(), e.getMessage());
            }
        }

        List<AudioTemplate> variantTemplates = audioTemplateMapper.findAllTemplates(sentenceId);
        if (variantTemplates != null) {
            for (AudioTemplate vt : variantTemplates) {
                File stdFile = standardAudioService.getStandardAudioFile(vt.getVariant(), sentenceTitle);
                if (stdFile == null || !stdFile.exists()) continue;

                try {
                    AudioFeatureExtractor.F0ExtractionResult stdResult =
                        AudioFeatureExtractor.extractF0WithFrames(stdFile.getAbsolutePath());
                    if (stdResult.mfccFeatures.length == 0) continue;

                    double mfccDistance = DTWUtil.calculateDTW(userMfcc, stdResult.mfccFeatures);
                    double f0Distance = DTWUtil.calculateF0Distance(userF0, stdResult.f0Features);
                    int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);
                    int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
                    int f0Score;
                    if (f0Distance == 0) {
                        f0Score = 50;
                    } else {
                        f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
                    }

                    double weight = vt.getIsPrimary() != null && vt.getIsPrimary() == 1 ? 2.0 : 1.0;

                    String variantName = getVariantDisplayName(vt.getVariant());
                    log.debug("多模板评测(标准) - 变体:{}, 分数:{}, MFCC:{}, F0:{}, 权重:{}",
                             variantName, score, mfccScore, f0Score, String.format("%.2f", weight));

                    evalResults.add(new TemplateEvalResult(score, mfccScore, f0Score, weight, variantName));
                } catch (Exception e) {
                    log.error("评测标准模板失败 - 变体:{}, 错误:{}", vt.getVariant(), e.getMessage());
                }
            }
        }

        if (evalResults.isEmpty()) {
            log.warn("所有模板评测均失败 - 用户:{}, 例句:{}", userId, sentenceId);
            return new ScoreResult(0, "所有模板评测失败", 0, false, 0, 0);
        }

        double totalWeight = 0;
        double weightedScore = 0;
        double weightedMfcc = 0;
        double weightedF0 = 0;
        String bestVariantName = null;
        int bestSingleScore = -1;
        String currentLanguageGroup = extractLanguageGroup(audioDialect);

        for (TemplateEvalResult r : evalResults) {
            totalWeight += r.weight;
            weightedScore += r.score * r.weight;
            weightedMfcc += r.mfccScore * r.weight;
            weightedF0 += r.f0Score * r.weight;
            if (r.score > bestSingleScore) {
                bestSingleScore = r.score;
                String variantLangGroup = extractLanguageGroupFromDisplayName(r.variantName);
                if (variantLangGroup.equals(currentLanguageGroup)) {
                    bestVariantName = r.variantName;
                }
            }
        }

        int fusedScore = (int) Math.round(weightedScore / totalWeight);
        int fusedMfcc = (int) Math.round(weightedMfcc / totalWeight);
        int fusedF0 = (int) Math.round(weightedF0 / totalWeight);

        fusedScore = Math.max(5, Math.min(100, fusedScore));
        fusedMfcc = Math.max(5, Math.min(100, fusedMfcc));
        fusedF0 = Math.max(5, Math.min(100, fusedF0));

        log.info("多模板加权融合 - 模板数:{}, 加权分:{}, MFCC:{}, F0:{}, 同语种最佳变体:{}",
                 evalResults.size(), fusedScore, fusedMfcc, fusedF0, bestVariantName);

        String feedback;
        String currentVariantName = getVariantDisplayName(audioDialect);
        if (bestVariantName != null && !bestVariantName.equals(currentVariantName)) {
            feedback = String.format("你说的其实比较像%s", bestVariantName);
        } else {
            feedback = String.format("%s发音匹配度%d分", currentVariantName, fusedScore);
        }
        return new ScoreResult(fusedScore, feedback,
            calculateCoinEarned(fusedScore), fusedScore >= 55, fusedMfcc, fusedF0);
    }

    // 模板权重：质量分越高权重越大，主模板额外*1.5
    private double calculateTemplateWeight(Integer qualityScore, Integer isPrimary) {
        double weight = 1.0;
        if (qualityScore != null && qualityScore > 0) {
            weight = qualityScore / 100.0;
            weight = Math.max(0.5, Math.min(2.0, weight));
        }
        if (isPrimary != null && isPrimary == 1) {
            weight *= 1.5;
        }
        return weight;
    }

    // 解析音频文件路径：优先从COS下载，其次本地路径，最后尝试备用路径
    private File resolveAudioFile(String audioPath) {
        if ("cos".equals(audioMode)) {
            String cosKey = convertToCosKey(audioPath);
            if (cosKey != null) {
                File cosFile = cosAudioService.downloadTestAudio(cosKey);
                if (cosFile != null) {
                    return cosFile;
                }
            }
        }

        File file = new File(audioPath);
        if (file.exists()) return file;

        String altPath = audioPath.replace("/home/miaocongxin/tester_audio/", "/home/miaocongxin/TestAudio/");
        File altFile = new File(altPath);
        if (altFile.exists()) {
            log.debug("使用备用路径 - 原路径:{}, 备用路径:{}", audioPath, altPath);
            return altFile;
        }

        log.warn("音频文件不存在 - 路径:{}", audioPath);
        return null;
    }

    // 本地路径转COS对象key
    private String convertToCosKey(String audioPath) {
        if (audioPath == null) return null;

        String key = audioPath;
        for (String prefix : new String[]{
            "/home/miaocongxin/TestAudio/",
            "/home/miaocongxin/tester_audio/",
            "TestAudio/"
        }) {
            if (key.startsWith(prefix)) {
                key = key.substring(prefix.length());
                return key;
            }
        }

        if (!key.startsWith("/") && !key.contains(":")) {
            return key;
        }

        return null;
    }

    private int calculateCoinEarned(int score) {
        if (score >= 85) return 10;
        if (score >= 70) return 5;
        if (score >= 55) return 2;
        return 0;
    }

    private static class TemplateEvalResult {
        final int score;
        final int mfccScore;
        final int f0Score;
        final double weight;
        final String variantName;

        TemplateEvalResult(int score, int mfccScore, int f0Score, double weight, String variantName) {
            this.score = score;
            this.mfccScore = mfccScore;
            this.f0Score = f0Score;
            this.weight = weight;
            this.variantName = variantName;
        }
    }
}
