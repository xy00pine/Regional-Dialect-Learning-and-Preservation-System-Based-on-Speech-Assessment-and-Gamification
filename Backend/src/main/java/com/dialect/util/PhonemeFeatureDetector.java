package com.dialect.util;

import java.util.ArrayList;
import java.util.List;

public class PhonemeFeatureDetector {
    
    public static class PhonemeFeatures {
        private int startIndex;
        private int endIndex;
        private double estimatedTone;
        private double aspirationScore;
        private double energy;
        
        public int getStartIndex() { return startIndex; }
        public void setStartIndex(int startIndex) { this.startIndex = startIndex; }
        public int getEndIndex() { return endIndex; }
        public void setEndIndex(int endIndex) { this.endIndex = endIndex; }
        public double getEstimatedTone() { return estimatedTone; }
        public void setEstimatedTone(double estimatedTone) { this.estimatedTone = estimatedTone; }
        public double getAspirationScore() { return aspirationScore; }
        public void setAspirationScore(double aspirationScore) { this.aspirationScore = aspirationScore; }
        public double getEnergy() { return energy; }
        public void setEnergy(double energy) { this.energy = energy; }
    }
    
    public static List<PhonemeFeatures> detectFeatures(
            double[] f0Curve,
            double[] energyCurve,
            int totalFrames,
            int phonemeCount
    ) {
        List<PhonemeFeatures> features = new ArrayList<>();
        
        if (phonemeCount <= 0 || totalFrames <= 0) {
            return features;
        }
        
        int framesPerPhoneme = Math.max(1, totalFrames / phonemeCount);
        
        for (int i = 0; i < phonemeCount; i++) {
            PhonemeFeatures pf = new PhonemeFeatures();
            int start = i * framesPerPhoneme;
            int end = Math.min((i + 1) * framesPerPhoneme, totalFrames);
            
            pf.setStartIndex(start);
            pf.setEndIndex(end);
            
            double avgF0 = calculateAverageF0(f0Curve, start, end);
            pf.setEstimatedTone(avgF0);
            
            double avgEnergy = calculateAverageEnergy(energyCurve, start, end);
            pf.setEnergy(avgEnergy);
            
            double highFreqRatio = estimateHighFrequencyRatio(avgEnergy);
            pf.setAspirationScore(highFreqRatio);
            
            features.add(pf);
        }
        
        return features;
    }
    
    private static double calculateAverageF0(double[] f0Curve, int start, int end) {
        if (f0Curve == null || f0Curve.length == 0) {
            return 0;
        }
        
        double sum = 0;
        int count = 0;
        
        for (int i = start; i < end && i < f0Curve.length; i++) {
            if (f0Curve[i] > 0) {
                sum += f0Curve[i];
                count++;
            }
        }
        
        return count > 0 ? sum / count : 0;
    }
    
    private static double calculateAverageEnergy(double[] energyCurve, int start, int end) {
        if (energyCurve == null || energyCurve.length == 0) {
            return 0;
        }
        
        double sum = 0;
        int count = 0;
        
        for (int i = start; i < end && i < energyCurve.length; i++) {
            sum += energyCurve[i];
            count++;
        }
        
        return count > 0 ? sum / count : 0;
    }
    
    private static double estimateHighFrequencyRatio(double energy) {
        return Math.min(1.0, energy / 1000.0);
    }
    
    public static int f0ToToneValue(double f0) {
        if (f0 <= 0) return 0;
        
        if (f0 < 150) return 1;
        if (f0 < 200) return 2;
        if (f0 < 250) return 3;
        if (f0 < 300) return 4;
        return 5;
    }
    
    public static boolean detectAspiration(double[] audioFrame, int sampleRate) {
        if (audioFrame == null || audioFrame.length == 0) {
            return false;
        }
        
        double zeroCrossings = 0;
        for (int i = 1; i < audioFrame.length; i++) {
            if ((audioFrame[i-1] >= 0 && audioFrame[i] < 0) ||
                (audioFrame[i-1] < 0 && audioFrame[i] >= 0)) {
                zeroCrossings++;
            }
        }
        
        double zcr = zeroCrossings / audioFrame.length * sampleRate / 2;
        
        return zcr > 3000;
    }
}
