package com.dialect.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PronunciationResultVO {

    private Integer score;
    private String feedback;
    private Integer coinEarned;
    private Integer currentCoin;
    private Boolean passed;
    private String grade;
    private Integer expEarned;
    private String ipaText;
    private List<PhonemeFeedback> phonemeFeedbacks;
    private Integer mfccScore;
    private Integer f0Score;
    private String dialectFeature;
    private Integer attemptCount;
    private Integer bestScore;
    private Double improvementRate;
    private List<ScoreHistory> scoreHistory;
    
    private Integer acousticScore;
    private Integer textAccuracyScore;
    private Integer semanticScore;
    private Integer ipaScore;
    private Integer fluencyScore;
    private String recognizedText;
    private String semanticFeedback;
    private Boolean usedDialectWord;
    private List<String> reviewSuggestions;
    private String evalId;
    private Boolean enhancementPending;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhonemeFeedback {
        private Integer index;
        private String phoneme;
        private Integer targetTone;
        private String targetToneName;
        private Boolean toneCorrect;
        private Boolean aspiratedCorrect;
        private Boolean retroflexCorrect;
        private String phonemeDescription;
        private String suggestion;
        private String pronunciationTip;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScoreHistory {
        private String date;
        private Integer score;
        private Integer mfccScore;
        private Integer f0Score;
    }
    
    public static String scoreToGrade(int score) {
        if (score >= 85) return "A";
        if (score >= 70) return "B";
        if (score >= 55) return "C";
        return "D";
    }
    
    public static int scoreToExp(int score) {
        if (score >= 90) return 25;
        if (score >= 80) return 20;
        if (score >= 60) return 15;
        return 5;
    }
    
    public static String getGradeDescription(String grade) {
        switch (grade) {
            case "A": return "太地道了！发音非常标准";
            case "B": return "不错！继续努力会更地道";
            case "C": return "还需要多加练习";
            case "D": return "建议多听示范音，模仿发音";
            default: return "";
        }
    }
}
