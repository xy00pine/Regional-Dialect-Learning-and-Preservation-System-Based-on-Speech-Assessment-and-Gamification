package com.dialect.util;

import com.dialect.dto.DetailedEvaluationResultVO;
import com.dialect.dto.DetailedEvaluationResultVO.PhonemeFeedback;

import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// 发音评分工具 - DTW评测+音素反馈生成
public final class PronunciationScoreUtil {

    // 方言币奖励：及格5币，优秀10币
    private static final int COIN_PASS = 5;
    private static final int COIN_EXCELLENT = 10;

    private PronunciationScoreUtil() {}

    // 单模板DTW评测（模块一关卡模式）
    public static ScoreResult evaluateWithDTW(String userAudioPath, String standardAudioPath) {
        try {
            // 两层静音检测：先RMS能量，再语音活动检测
            try {
                if (AudioFeatureExtractor.isRawAudioSilent(userAudioPath)) {
                    return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
                }
            } catch (Exception e) {
                logSilentDetection("evaluateWithDTW-RMS跳过", userAudioPath);
            }

            try {
                if (!AudioFeatureExtractor.hasVoice(userAudioPath)) {
                    return new ScoreResult(0, "未检测到语音，请重新录音", 0, false, 0, 0);
                }
            } catch (Exception e) {
                logSilentDetection("evaluateWithDTW-能量检测跳过", userAudioPath);
            }

            // 提取MFCC+F0特征
            AudioFeatureExtractor.F0ExtractionResult userResult =
                AudioFeatureExtractor.extractF0WithFrames(userAudioPath);
            AudioFeatureExtractor.F0ExtractionResult standardResult =
                AudioFeatureExtractor.extractF0WithFrames(standardAudioPath);

            double[][] userFeatures = userResult.mfccFeatures;
            double[][] standardFeatures = standardResult.mfccFeatures;
            double[] userF0 = userResult.f0Features;
            double[] standardF0 = standardResult.f0Features;

            if (userFeatures.length == 0 || standardFeatures.length == 0) {
                return new ScoreResult(0, "音频特征提取失败", 0, false, 0, 0);
            }

            // DTW距离计算 + 分数映射
            double mfccDistance = DTWUtil.calculateDTW(userFeatures, standardFeatures);
            double f0Distance = DTWUtil.calculateF0Distance(userF0, standardF0);

            int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
            int f0Score;
            if (f0Distance == 0) {
                f0Score = 50;
            } else {
                f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
            }

            int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);

            return generateScoreResult(score, mfccScore, f0Score);
        } catch (UnsupportedAudioFileException e) {
            return new ScoreResult(0, "音频格式不支持", 0, false, 0, 0);
        } catch (IOException e) {
            return new ScoreResult(0, "音频文件读取失败", 0, false, 0, 0);
        } catch (Exception e) {
            return new ScoreResult(0, "评测失败: " + e.getMessage(), 0, false, 0, 0);
        }
    }

    private static void logSilentDetection(String method, String path) {
        try {
            System.out.println(method + ": 检测到静音音频 - " + path);
        } catch (Exception ignored) {}
    }

    // 多模板评测（模块二例句学习），取所有模板的平均分
    public static DetailedEvaluationResultVO evaluateWithMultipleTemplates(
            String userAudioPath, List<String> templateAudioPaths, String ipaText) {
        DetailedEvaluationResultVO result = new DetailedEvaluationResultVO();

        try {
            // 静音检测
            try {
                if (AudioFeatureExtractor.isRawAudioSilent(userAudioPath)) {
                    result.setScore(0);
                    result.setFeedback("未检测到语音，请重新录音");
                    result.setGrade("D");
                    return result;
                }
            } catch (Exception e) {
                logSilentDetection("evaluateWithMultipleTemplates-RMS跳过", userAudioPath);
            }

            try {
                if (!AudioFeatureExtractor.hasVoice(userAudioPath)) {
                    result.setScore(0);
                    result.setFeedback("未检测到语音，请重新录音");
                    result.setGrade("D");
                    return result;
                }
            } catch (Exception e) {
                logSilentDetection("evaluateWithMultipleTemplates-能量检测跳过", userAudioPath);
            }

            AudioFeatureExtractor.F0ExtractionResult userResult =
                AudioFeatureExtractor.extractF0WithFrames(userAudioPath);

            if (userResult.mfccFeatures.length == 0) {
                result.setScore(0);
                result.setFeedback("音频特征提取失败");
                result.setGrade("D");
                return result;
            }

            // 对每个模板做DTW，取平均分
            int totalScore = 0;
            int totalMfccScore = 0;
            int totalF0Score = 0;
            int validTemplates = 0;

            for (String templatePath : templateAudioPaths) {
                File templateFile = new File(templatePath);
                if (!templateFile.exists()) continue;

                try {
                    AudioFeatureExtractor.F0ExtractionResult templateResult =
                        AudioFeatureExtractor.extractF0WithFrames(templatePath);

                    if (templateResult.mfccFeatures.length == 0) continue;

                    double mfccDistance = DTWUtil.calculateDTW(
                        userResult.mfccFeatures, templateResult.mfccFeatures);
                    double f0Distance = DTWUtil.calculateF0Distance(
                        userResult.f0Features, templateResult.f0Features);

                    int score = DTWUtil.calculateFusedScore(mfccDistance, f0Distance);
                    int mfccScore = DTWUtil.mapDistanceToScore(mfccDistance);
                    int f0Score;
                    if (f0Distance == 0) {
                        f0Score = 50;
                    } else {
                        f0Score = DTWUtil.mapF0DistanceToScore(f0Distance);
                    }

                    totalScore += score;
                    totalMfccScore += mfccScore;
                    totalF0Score += f0Score;
                    validTemplates++;
                } catch (Exception e) {
                    continue;
                }
            }

            if (validTemplates == 0) {
                result.setScore(0);
                result.setFeedback("标准音频加载失败");
                result.setGrade("D");
                return result;
            }

            int avgScore = totalScore / validTemplates;
            int avgMfccScore = totalMfccScore / validTemplates;
            int avgF0Score = totalF0Score / validTemplates;

            result.setScore(avgScore);
            result.setMfccScore(avgMfccScore);
            result.setF0Score(avgF0Score);
            result.setGrade(DetailedEvaluationResultVO.scoreToGrade(avgScore));
            result.setExpEarned(DetailedEvaluationResultVO.scoreToExp(avgScore));
            result.setPassed(avgScore >= 60);
            result.setIpaText(ipaText);

            // 根据音标生成逐字反馈
            List<PhonemeFeedback> feedbacks = generatePhonemeFeedbacks(
                ipaText, userResult.f0Features, avgMfccScore, avgF0Score);
            result.setPhonemeFeedbacks(feedbacks);

            result.setFeedback(generateDetailedFeedback(avgScore, avgMfccScore, avgF0Score, feedbacks));

        } catch (Exception e) {
            result.setScore(0);
            result.setFeedback("评测失败: " + e.getMessage());
            result.setGrade("D");
        }

        return result;
    }

    // 根据IPA音标+用户F0曲线生成逐字发音反馈
    private static List<PhonemeFeedback> generatePhonemeFeedbacks(
            String ipaText, double[] userF0, int mfccScore, int f0Score) {
        List<PhonemeFeedback> feedbacks = new ArrayList<>();

        if (ipaText == null || ipaText.isEmpty()) return feedbacks;

        List<IPAParser.Phoneme> phonemes = IPAParser.parse(ipaText);

        // 没有F0数据时只返回基本信息
        if (userF0 == null || userF0.length == 0) {
            for (int i = 0; i < phonemes.size() && i < 10; i++) {
                IPAParser.Phoneme p = phonemes.get(i);
                PhonemeFeedback pf = new PhonemeFeedback();
                pf.setIndex(i);
                pf.setPhoneme(p.getText());
                pf.setTargetTone(p.getTone());
                pf.setToneCorrect(true);
                pf.setAspiratedCorrect(true);
                feedbacks.add(pf);
            }
            return feedbacks;
        }

        int totalFrames = userF0.length;
        // 把F0帧均匀分配给每个音素
        int framesPerPhoneme = Math.max(1, totalFrames / phonemes.size());

        for (int i = 0; i < phonemes.size() && i < 10; i++) {
            IPAParser.Phoneme p = phonemes.get(i);
            PhonemeFeedback pf = new PhonemeFeedback();
            pf.setIndex(i);
            pf.setPhoneme(p.getText());
            pf.setTargetTone(p.getTone());

            int startFrame = i * framesPerPhoneme;
            int endFrame = Math.min((i + 1) * framesPerPhoneme, totalFrames);

            // 用该音素区间的平均F0估算声调
            double avgF0 = calculateAverageF0(userF0, startFrame, endFrame);
            int estimatedTone = f0ToToneValue(avgF0);

            boolean toneCorrect = isToneCorrect(p.getTone(), estimatedTone, f0Score);
            pf.setToneCorrect(toneCorrect);

            // 送气音判断：如果整体mfccScore低，说明发音不够清晰
            boolean aspiratedCorrect = !p.isAspirated() || mfccScore >= 70;
            pf.setAspiratedCorrect(aspiratedCorrect);

            StringBuilder suggestion = new StringBuilder();

            if (!toneCorrect && p.getTone() > 0) {
                String toneAdvice = getToneAdvice(p.getTone(), estimatedTone);
                suggestion.append(toneAdvice);
            }

            if (!aspiratedCorrect && p.isAspirated()) {
                if (suggestion.length() > 0) suggestion.append("；");
                suggestion.append("送气音要用力呼气，像吹灭蜡烛一样");
            }

            pf.setSuggestion(suggestion.length() > 0 ? suggestion.toString() : null);

            feedbacks.add(pf);
        }

        return feedbacks;
    }

    private static double calculateAverageF0(double[] f0, int start, int end) {
        double sum = 0;
        int count = 0;
        for (int i = start; i < end && i < f0.length; i++) {
            if (f0[i] > 0) {
                sum += f0[i];
                count++;
            }
        }
        return count > 0 ? sum / count : 0;
    }

    // F0均值粗略映射到声调值（1-5，对应低到高）
    private static int f0ToToneValue(double f0) {
        if (f0 <= 0) return 0;
        if (f0 < 150) return 1;
        if (f0 < 200) return 2;
        if (f0 < 250) return 3;
        if (f0 < 300) return 4;
        return 5;
    }

    // 声调是否正确：F0分数高就宽容，低就严格
    private static boolean isToneCorrect(int targetTone, int estimatedTone, int f0Score) {
        if (targetTone <= 0) return true;
        if (f0Score >= 80) return true;

        int targetBase = targetTone / 10;
        return Math.abs(targetBase - estimatedTone) <= 1;
    }

    // 根据目标声调生成练习建议
    private static String getToneAdvice(int targetTone, int estimatedTone) {
        int toneBase = targetTone / 10;
        String toneName;
        String advice;

        switch (toneBase) {
            case 5:
            case 4:
                toneName = "高降调";
                advice = "声调要从高往下降，像叹气一样";
                break;
            case 3:
                toneName = "中调";
                advice = "声调保持中等高度，不要太高也不要太低";
                break;
            case 2:
                toneName = "升调";
                advice = "声调要从低往上升，像提问一样";
                break;
            case 1:
            case 0:
                toneName = "低调";
                advice = "声调要压低，声音放沉稳";
                break;
            default:
                toneName = "特殊调";
                advice = "注意声调变化";
        }

        if (targetTone >= 50) {
            return "第" + (toneBase) + "声(" + toneName + ")，" + advice;
        } else if (targetTone >= 30) {
            return "中升调，声音先平后升";
        } else if (targetTone >= 20) {
            return "升调，声音从低到高";
        } else {
            return "声调需要调整";
        }
    }

    // 综合反馈文案
    private static String generateDetailedFeedback(
            int score, int mfccScore, int f0Score, List<PhonemeFeedback> feedbacks) {
        StringBuilder sb = new StringBuilder();

        if (score >= 80) {
            sb.append("太地道了！发音非常标准。");
        } else if (score >= 60) {
            sb.append("不错，继续努力！");
        } else {
            sb.append("还需要多加练习。");
        }

        if (mfccScore < 70) {
            sb.append(" 发音准确度有待提高。");
        }
        if (f0Score < 70) {
            sb.append(" 声调需要调整。");
        }

        for (PhonemeFeedback pf : feedbacks) {
            if (pf.getSuggestion() != null) {
                sb.append(String.format(" 第%d字%s。", pf.getIndex() + 1, pf.getSuggestion()));
            }
        }

        return sb.toString();
    }

    // 根据分数生成结果（反馈文案+方言币+是否通过）
    private static ScoreResult generateScoreResult(int score, int mfccScore, int f0Score) {
        String feedback;
        int coinEarned;
        boolean passed;
        if (score >= 80) {
            feedback = "太地道了！";
            coinEarned = COIN_EXCELLENT;
            passed = true;
        } else if (score >= 60) {
            feedback = "再顺一点就更像本地人了";
            coinEarned = COIN_PASS;
            passed = true;
        } else {
            feedback = "再试一次，马上拿捏";
            coinEarned = 0;
            passed = false;
        }
        return new ScoreResult(score, feedback, coinEarned, passed, mfccScore, f0Score);
    }

    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class ScoreResult {
        private final int score;
        private final String feedback;
        private final int coinEarned;
        private final boolean passed;
        private final int mfccScore;
        private final int f0Score;
        private final int fluencyScore;

        public ScoreResult(int score, String feedback, int coinEarned, boolean passed) {
            this(score, feedback, coinEarned, passed, score, score, 0);
        }

        public ScoreResult(int score, String feedback, int coinEarned, boolean passed, int mfccScore, int f0Score) {
            this(score, feedback, coinEarned, passed, mfccScore, f0Score, 0);
        }
    }
}
