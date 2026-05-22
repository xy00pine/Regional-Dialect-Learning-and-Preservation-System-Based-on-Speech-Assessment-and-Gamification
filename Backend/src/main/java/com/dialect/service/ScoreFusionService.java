package com.dialect.service;

import com.dialect.util.DoubaoClient;

public interface ScoreFusionService {
    int fuseScores(int acousticScore, int textAccuracy, DoubaoClient.SemanticResult semanticResult);

    int fuseScoresWithFluency(int acousticScore, int textAccuracy, DoubaoClient.SemanticResult semanticResult, int fluencyScore);

    String determineGrade(int score, int fluencyScore, int mfccScore, int f0Score);
}
