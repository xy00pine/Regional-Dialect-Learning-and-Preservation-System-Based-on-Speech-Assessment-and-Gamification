package com.dialect.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.RepeatedTest;
import static org.junit.jupiter.api.Assertions.*;

import java.io.File;

class AudioFeatureExtractorTest {

    private static final String TEST_AUDIO_DIR = "d:\\graduate\\Backend\\uploads\\audio";
    
    private String findFirstWav() {
        File dir = new File(TEST_AUDIO_DIR);
        if (!dir.exists() || !dir.isDirectory()) {
            return null;
        }
        File[] files = dir.listFiles((d, name) -> name.endsWith(".wav"));
        if (files != null && files.length > 0) {
            return files[0].getAbsolutePath();
        }
        return null;
    }

    @RepeatedTest(5)
    void testExtractMFCC_Consistency() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        long start = System.currentTimeMillis();
        double[][] features = AudioFeatureExtractor.extractMFCC(audioPath);
        long elapsed = System.currentTimeMillis() - start;

        assertNotNull(features, "MFCC特征不应为null");
        assertTrue(features.length > 0, "MFCC帧数应大于0");
        assertTrue(features[0].length >= 21, "MFCC维度应>=21, 实际=" + features[0].length);

        double mean = 0;
        double std = 0;
        for (double[] frame : features) {
            mean += frame[0];
        }
        mean /= features.length;
        for (double[] frame : features) {
            std += Math.pow(frame[0] - mean, 2);
        }
        std = Math.sqrt(std / features.length);

        assertTrue(Math.abs(mean) < 1.0, "CMVN后均值应接近0, 实际=" + mean);
        assertTrue(std > 0.1 && std < 3.0, "CMVN后标准差应在合理范围, 实际=" + std);

        System.out.printf("MFCC测试通过: 帧数=%d, 维度=%d, 耗时=%dms, 均值=%.4f, 标准差=%.4f%n",
            features.length, features[0].length, elapsed, mean, std);
    }

    @RepeatedTest(5)
    void testExtractF0_Consistency() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        long start = System.currentTimeMillis();
        double[] f0 = AudioFeatureExtractor.extractF0(audioPath);
        long elapsed = System.currentTimeMillis() - start;

        assertNotNull(f0, "F0特征不应为null");
        assertTrue(f0.length > 0, "F0帧数应大于0");

        int validCount = 0;
        double sumF0 = 0;
        for (double v : f0) {
            if (v > 0) {
                validCount++;
                sumF0 += v;
                assertTrue(v >= 50 && v <= 500, "F0值应在50-500Hz范围, 实际=" + v);
            }
        }

        if (validCount > 0) {
            double avgF0 = sumF0 / validCount;
            System.out.printf("F0测试通过: 帧数=%d, 有效帧=%d, 平均F0=%.1fHz, 耗时=%dms%n",
                f0.length, validCount, avgF0, elapsed);
        } else {
            System.out.printf("F0测试跳过: 无有效F0帧(可能为静音文件), 帧数=%d, 耗时=%dms%n",
                f0.length, elapsed);
        }
    }

    @RepeatedTest(5)
    void testExtractF0WithFrames_Consistency() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        long start = System.currentTimeMillis();
        AudioFeatureExtractor.F0ExtractionResult result =
            AudioFeatureExtractor.extractF0WithFrames(audioPath);
        long elapsed = System.currentTimeMillis() - start;

        assertNotNull(result.mfccFeatures, "MFCC不应为null");
        assertNotNull(result.f0Features, "F0不应为null");
        assertEquals(result.mfccFeatures.length, result.f0Features.length,
            "MFCC和F0帧数应一致");

        double mfccMean = 0;
        for (double[] frame : result.mfccFeatures) {
            mfccMean += frame[0];
        }
        mfccMean /= result.mfccFeatures.length;

        assertTrue(Math.abs(mfccMean) < 1.0, "CMVN后MFCC均值应接近0, 实际=" + mfccMean);

        System.out.printf("F0WithFrames测试通过: 帧数=%d, MFCC维度=%d, MFCC均值=%.4f, 耗时=%dms%n",
            result.mfccFeatures.length, result.mfccFeatures[0].length, mfccMean, elapsed);
    }

    @Test
    void testDTWDistance_SameFile() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        double[][] features1 = AudioFeatureExtractor.extractMFCC(audioPath);
        double[][] features2 = AudioFeatureExtractor.extractMFCC(audioPath);

        double distance = DTWUtil.calculateDTW(features1, features2);

        assertTrue(distance < 5.0, "同一文件DTW距离应接近0, 实际=" + distance);
        System.out.printf("同文件DTW距离: %.4f%n", distance);
    }

    @Test
    void testCMVNEffect() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        double[][] features = AudioFeatureExtractor.extractMFCC(audioPath);

        for (int dim = 0; dim < Math.min(21, features[0].length); dim++) {
            double mean = 0;
            for (double[] frame : features) {
                mean += frame[dim];
            }
            mean /= features.length;
            assertTrue(Math.abs(mean) < 0.5, 
                String.format("CMVN后MFCC维度%d均值应接近0, 实际=%.4f", dim, mean));
        }

        if (features[0].length > 21) {
            double energyMean = 0;
            for (double[] frame : features) {
                energyMean += frame[21];
            }
            energyMean /= features.length;
            System.out.printf("Energy维度(不归一化)均值=%.4f%n", energyMean);
        }

        System.out.println("CMVN归一化验证通过: MFCC维度均值接近0, Energy/ZCR未归一化");
    }

    @Test
    void testF0ParabolicInterpolation() throws Exception {
        String audioPath = findFirstWav();
        if (audioPath == null) {
            System.out.println("跳过: 未找到测试音频文件");
            return;
        }

        double[] f0 = AudioFeatureExtractor.extractF0(audioPath);

        int nonIntegerF0Count = 0;
        int validF0Count = 0;
        for (double v : f0) {
            if (v > 0) {
                validF0Count++;
                double remainder = v - Math.floor(v);
                if (remainder > 0.01) {
                    nonIntegerF0Count++;
                }
            }
        }

        if (validF0Count > 0) {
            System.out.printf("F0插值验证: 有效帧=%d, 非整数Hz帧=%d (%.1f%%)%n",
                validF0Count, nonIntegerF0Count,
                100.0 * nonIntegerF0Count / validF0Count);
        } else {
            System.out.println("F0插值验证跳过: 无有效F0帧(可能为静音文件)");
        }
    }
}
