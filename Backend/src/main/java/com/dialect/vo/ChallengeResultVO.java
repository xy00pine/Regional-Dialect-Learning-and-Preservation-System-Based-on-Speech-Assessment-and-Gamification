package com.dialect.vo;

import lombok.Data;
import java.util.List;

@Data
public class ChallengeResultVO {
    private int score;
    private String grade;
    private String matchedVariant;
    private String matchedVariantName;
    private String feedback;
    private int coinEarned;
    private int userCoin;
    private boolean passed;
    private Integer mfccScore;
    private Integer f0Score;
    
    private List<VariantProbability> topVariants;
    
    @Data
    public static class VariantProbability {
        private String variant;
        private String variantName;
        private int probability;
        private boolean isAuthentic;
        
        public VariantProbability() {}
        
        public VariantProbability(String variant, String variantName, int probability, boolean isAuthentic) {
            this.variant = variant;
            this.variantName = variantName;
            this.probability = probability;
            this.isAuthentic = isAuthentic;
        }
    }
}
