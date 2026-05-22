package com.dialect.service;

import java.util.List;
import java.util.Map;

public interface SentenceService {
    List<Map<String, Object>> listSentences(Long userId, String dialect, String variant, Integer difficulty);
    Map<String, Object> markAsLearned(Long userId, Long sentenceId, String dialect, String variant);
    Map<String, Object> getProgress(Long userId, String dialect, String variant);
}
