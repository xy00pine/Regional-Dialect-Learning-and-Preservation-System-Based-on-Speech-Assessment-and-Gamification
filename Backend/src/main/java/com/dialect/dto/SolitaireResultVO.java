package com.dialect.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SolitaireResultVO {
    private int score;
    private String feedback;
    private int coinEarned;
    private int currentCoin;
    private boolean passed;
    private int bestScore;
    private int attemptCount;
}
