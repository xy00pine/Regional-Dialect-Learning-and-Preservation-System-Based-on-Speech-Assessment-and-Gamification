package com.dialect.service;

import java.util.List;
import java.util.Map;

public interface CultureService {
    List<Map<String, Object>> listCultures(Long userId, String dialect);
    Map<String, Object> getCultureDetail(Long id);
    Map<String, Object> unlockWithCoin(Long userId, Long cultureId);
    Map<String, Object> getProgress(Long userId, String dialect);
}
