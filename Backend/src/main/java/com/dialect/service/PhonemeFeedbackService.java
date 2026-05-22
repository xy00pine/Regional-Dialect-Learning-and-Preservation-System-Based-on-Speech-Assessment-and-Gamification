package com.dialect.service;

import com.dialect.dto.PronunciationResultVO;
import com.dialect.dto.PronunciationResultVO.PhonemeFeedback;

import java.util.List;

public interface PhonemeFeedbackService {
    List<PhonemeFeedback> generateFeedbacks(String ipaText, int score, int mfccScore, int f0Score);
}
