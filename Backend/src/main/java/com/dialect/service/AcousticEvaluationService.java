package com.dialect.service;

import com.dialect.entity.AudioTemplate;
import com.dialect.util.PronunciationScoreUtil.ScoreResult;

import java.util.List;

public interface AcousticEvaluationService {

    ScoreResult evaluateSingle(String userAudioPath, String standardAudioPath);

    ScoreResult evaluateWithMultiTemplate(Long userId, Long sentenceId, String userAudioPath,
                                           List<AudioTemplate> templates, String audioDialect,
                                           String sentenceTitle);
}
