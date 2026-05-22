package com.dialect.util;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

// DTW动态时间规整 - 核心声学距离计算
// 用Sakoe-Chiba带约束加速，避免O(n^2)全量计算
@Slf4j
public class DTWUtil {

    // 带宽比例，控制搜索范围
    private static final double BAND_RATIO = 0.1;

    // 带约束DTW主入口
    public static double calculateDTW(double[][] seq1, double[][] seq2) {
        if (seq1 == null || seq2 == null || seq1.length == 0 || seq2.length == 0) {
            return Double.MAX_VALUE;
        }

        int n = seq1.length;
        int m = seq2.length;
        int band = (int) (Math.max(n, m) * BAND_RATIO);
        band = Math.max(band, 1);

        log.debug("DTW: seq1={}, seq2={}, band={}", n, m, band);

        double[][] dtw = new double[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= m; j++) {
                dtw[i][j] = Double.MAX_VALUE;
            }
        }
        dtw[0][0] = 0;

        // 只在band宽度内搜索，大幅减少计算量
        for (int i = 1; i <= n; i++) {
            int jStart = Math.max(1, i - band);
            int jEnd = Math.min(m, i + band);
            for (int j = jStart; j <= jEnd; j++) {
                double cost = weightedDistance(seq1[i - 1], seq2[j - 1]);
                dtw[i][j] = cost + Math.min(Math.min(dtw[i - 1][j], dtw[i][j - 1]), dtw[i - 1][j - 1]);
            }
        }

        double rawAccumulatedDistance = dtw[n][m];
        // 带约束可能找不到路径，回退到无约束
        if (rawAccumulatedDistance == Double.MAX_VALUE) {
            log.debug("DTW带约束路径未找到，回退到无约束");
            rawAccumulatedDistance = calculateDTWWithoutBand(seq1, seq2);
        }

        // 归一化：按短序列帧数取平均，再乘系数缩放
        double avgFrameDistance = rawAccumulatedDistance / Math.min(n, m);
        double scaledDistance = avgFrameDistance * 1.5;
        // 长度差异惩罚：两段音频长度差太多要扣分
        double lengthRatio = (double) Math.min(n, m) / Math.max(n, m);
        double lengthPenalty = Math.pow(lengthRatio, 0.05);
        double finalDistance = scaledDistance / lengthPenalty;

        log.debug("DTW: raw={}, avg={}, scaled={}, ratio={}, penalty={}, final={}",
            String.format("%.2f", rawAccumulatedDistance),
            String.format("%.4f", avgFrameDistance),
            String.format("%.4f", scaledDistance),
            String.format("%.4f", lengthRatio),
            String.format("%.4f", lengthPenalty),
            String.format("%.4f", finalDistance));

        return finalDistance;
    }

    // 无约束DTW，O(n*m)全量计算，只在带约束失败时兜底
    private static double calculateDTWWithoutBand(double[][] seq1, double[][] seq2) {
        int n = seq1.length;
        int m = seq2.length;
        double[][] dtw = new double[n + 1][m + 1];
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= m; j++) {
                dtw[i][j] = Double.MAX_VALUE;
            }
        }
        dtw[0][0] = 0;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                double cost = weightedDistance(seq1[i - 1], seq2[j - 1]);
                dtw[i][j] = cost + Math.min(Math.min(dtw[i - 1][j], dtw[i][j - 1]), dtw[i - 1][j - 1]);
            }
        }
        return dtw[n][m];
    }

    // 加权欧式距离 - MFCC低维(前3维)权重高，F0和过零率权重低
    private static double weightedDistance(double[] vec1, double[] vec2) {
        if (vec1 == null || vec2 == null || vec1.length != vec2.length) return Double.MAX_VALUE;
        double sum = 0;
        int numFeatures = vec1.length;
        for (int i = 0; i < numFeatures; i++) {
            double diff = vec1[i] - vec2[i];
            double weight = getWeight(i, numFeatures);
            sum += weight * diff * diff;
        }
        return Math.sqrt(sum / numFeatures);
    }

    // 特征权重分配：前3维MFCC最重要，中间次之，F0中等，过零率最低
    private static double getWeight(int index, int totalFeatures) {
        if (totalFeatures <= 21) return 1.0;
        int mfccDim = totalFeatures - 2;
        if (index < mfccDim) {
            if (index < 3) return 1.5;   // 前3维MFCC，区分度最高
            else if (index < 10) return 1.2;
            else return 1.0;
        } else if (index == mfccDim) {
            return 1.5;                   // F0
        } else {
            return 0.8;                   // 过零率
        }
    }

    // 调试用：打印两段音频的特征分布对比
    public static void printFeatureComparison(double[][] seq1, double[][] seq2) {
        if (seq1 == null || seq2 == null || seq1.length == 0 || seq2.length == 0) return;
        log.debug("Feature dim={}", seq1[0].length);
        int numFeatures = Math.min(seq1[0].length, 10);
        for (int dim = 0; dim < numFeatures; dim++) {
            double min1 = Double.MAX_VALUE, max1 = Double.MIN_VALUE;
            double min2 = Double.MAX_VALUE, max2 = Double.MIN_VALUE;
            double sum1 = 0, sum2 = 0;
            for (double[] frame : seq1) { min1 = Math.min(min1, frame[dim]); max1 = Math.max(max1, frame[dim]); sum1 += frame[dim]; }
            for (double[] frame : seq2) { min2 = Math.min(min2, frame[dim]); max2 = Math.max(max2, frame[dim]); sum2 += frame[dim]; }
            log.debug("[{}] std[{:.4f}~{:.4f},avg={:.4f}] usr[{:.4f}~{:.4f},avg={:.4f}]",
                dim, min1, max1, sum1 / seq1.length, min2, max2, sum2 / seq2.length);
        }
    }

    private static String getFeatureName(int index, int totalFeatures) {
        if (totalFeatures <= 21) return "MFCC" + (index + 1);
        int mfccDim = totalFeatures - 2;
        if (index < mfccDim) return "MFCC" + (index + 1);
        else if (index == mfccDim) return "Energy";
        else return "ZCR";
    }

    // DTW距离 -> 0~100分，指数衰减映射
    public static int mapDistanceToScore(double distance) {
        double score = 100.0 * Math.exp(-0.03 * distance);
        return (int) Math.max(5, Math.min(100, score));
    }

    // F0距离 -> 0~100分，衰减系数更小（F0距离本身数值大）
    public static int mapF0DistanceToScore(double distance) {
        double score = 100.0 * Math.exp(-0.015 * distance);
        return (int) Math.max(5, Math.min(100, score));
    }

    // F0声调距离计算：基于归一化互相关+斜率相似度+范围相似度
    public static double calculateF0Distance(double[] f0_1, double[] f0_2) {
        if (f0_1 == null || f0_2 == null || f0_1.length == 0 || f0_2.length == 0) return 0;

        // 过滤掉静音帧（F0=0表示无声）
        List<Double> validF0_1 = new ArrayList<>();
        List<Double> validF0_2 = new ArrayList<>();
        for (double f : f0_1) { if (f > 0) validF0_1.add(f); }
        for (double f : f0_2) { if (f > 0) validF0_2.add(f); }

        if (validF0_1.size() < 3 || validF0_2.size() < 3) {
            log.debug("F0: valid frames insufficient, skip F0 scoring");
            return 0;
        }

        // Z-score归一化，消除说话人基频差异
        double mean1 = 0, mean2 = 0;
        for (double f : validF0_1) mean1 += f;
        for (double f : validF0_2) mean2 += f;
        mean1 /= validF0_1.size();
        mean2 /= validF0_2.size();

        double std1 = 0, std2 = 0;
        for (double f : validF0_1) std1 += Math.pow(f - mean1, 2);
        for (double f : validF0_2) std2 += Math.pow(f - mean2, 2);
        std1 = Math.sqrt(std1 / validF0_1.size());
        std2 = Math.sqrt(std2 / validF0_2.size());

        double[] normalized1 = new double[validF0_1.size()];
        double[] normalized2 = new double[validF0_2.size()];
        for (int i = 0; i < validF0_1.size(); i++) normalized1[i] = (validF0_1.get(i) - mean1) / (std1 + 1e-10);
        for (int i = 0; i < validF0_2.size(); i++) normalized2[i] = (validF0_2.get(i) - mean2) / (std2 + 1e-10);

        // 三个维度的相似度：互相关、声调走势斜率、声调变化范围
        int minLen = Math.min(normalized1.length, normalized2.length);
        double correlation = 0;
        for (int i = 0; i < minLen; i++) correlation += normalized1[i] * normalized2[i];
        correlation /= minLen;

        double slope1 = calculateSlope(normalized1);
        double slope2 = calculateSlope(normalized2);
        double slopeSimilarity = 1.0 - Math.abs(slope1 - slope2) / (Math.abs(slope1) + Math.abs(slope2) + 1e-10);

        double range1 = calculateRange(normalized1);
        double range2 = calculateRange(normalized2);
        double rangeSimilarity = 1.0 - Math.abs(range1 - range2) / (Math.max(range1, range2) + 1e-10);

        // 加权合成F0距离：互相关50% + 斜率30% + 范围20%
        double f0Distance = (1 - correlation) * 50 + (1 - slopeSimilarity) * 30 + (1 - rangeSimilarity) * 20;

        log.debug("F0: corr={}, slopeSim={}, rangeSim={}, dist={}",
            String.format("%.4f", correlation),
            String.format("%.4f", slopeSimilarity),
            String.format("%.4f", rangeSimilarity),
            String.format("%.4f", f0Distance));

        return f0Distance;
    }

    // 线性回归斜率，衡量声调整体走势
    private static double calculateSlope(double[] sequence) {
        if (sequence.length < 2) return 0;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        int n = sequence.length;
        for (int i = 0; i < n; i++) { sumX += i; sumY += sequence[i]; sumXY += i * sequence[i]; sumX2 += i * i; }
        return (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX + 1e-10);
    }

    private static double calculateRange(double[] sequence) {
        if (sequence.length == 0) return 0;
        double min = Double.MAX_VALUE, max = Double.MIN_VALUE;
        for (double val : sequence) { min = Math.min(min, val); max = Math.max(max, val); }
        return max - min;
    }

    // MFCC和F0分数融合：MFCC 70% + F0 30%
    public static int calculateFusedScore(double mfccDistance, double f0Distance) {
        double mfccWeight = 0.7;
        double f0Weight = 0.3;
        double mfccScore = 100.0 * Math.exp(-0.03 * mfccDistance);
        double f0Score;
        if (f0Distance == 0) {
            // F0数据不足时给个中间分，不拖后腿也不加分
            f0Score = 50.0;
        } else {
            f0Score = 100.0 * Math.exp(-0.015 * f0Distance);
        }
        double fusedScore = mfccWeight * mfccScore + f0Weight * f0Score;

        log.debug("Fusion: mfccDist={}, mfccScore={}, f0Dist={}, f0Score={}, final={}",
            String.format("%.2f", mfccDistance), String.format("%.1f", mfccScore),
            String.format("%.2f", f0Distance), String.format("%.1f", f0Score),
            String.format("%.1f", fusedScore));

        return (int) Math.max(5, Math.min(100, fusedScore));
    }
}
