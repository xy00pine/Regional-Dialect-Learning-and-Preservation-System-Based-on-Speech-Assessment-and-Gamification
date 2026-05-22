package com.dialect.vo;

import lombok.Data;

import java.util.List;

@Data
public class DetailedFeedbackVO {
    private int totalScore;
    private int mfccScore;
    private int f0Score;
    private String generalFeedback;
    private List<PhonemeFeedback> phonemeFeedbacks;
    
    @Data
    public static class PhonemeFeedback {
        private int index;
        private String phoneme;
        private int targetTone;
        private int userTone;
        private boolean toneCorrect;
        private boolean aspiratedCorrect;
        private String suggestion;
    }
}
