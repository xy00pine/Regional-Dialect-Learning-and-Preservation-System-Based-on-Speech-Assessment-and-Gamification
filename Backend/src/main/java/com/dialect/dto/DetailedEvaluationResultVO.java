package com.dialect.dto;

import lombok.Data;
import java.util.List;

@Data
public class DetailedEvaluationResultVO {
    private String grade;
    private int score;
    private int mfccScore;
    private int f0Score;
    private int expEarned;
    private String feedback;
    private List<PhonemeFeedback> phonemeFeedbacks;
    private String ipaText;
    private int currentCoin;
    private boolean passed;
    private boolean improved;
    private int previousScore;
    
    @Data
    public static class PhonemeFeedback {
        private int index;
        private String phoneme;
        private int targetTone;
        private boolean toneCorrect;
        private boolean aspiratedCorrect;
        private String suggestion;
    }
    
    public static String scoreToGrade(int score) {
        if (score >= 90) return "A";
        if (score >= 80) return "B";
        if (score >= 60) return "C";
        return "D";
    }
    
    public static int scoreToExp(int score) {
        if (score >= 90) return 25;
        if (score >= 80) return 20;
        if (score >= 60) return 15;
        if (score >= 40) return 10;
        return 5;
    }
}
