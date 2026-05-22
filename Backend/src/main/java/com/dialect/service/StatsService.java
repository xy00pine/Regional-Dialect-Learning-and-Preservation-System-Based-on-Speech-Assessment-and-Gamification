package com.dialect.service;

import java.util.List;
import java.util.Map;

public interface StatsService {
    
    Map<String, Object> getLearningOverview(Long userId);
    
    List<Map<String, Object>> getScoreTrend(Long userId, int days);
    
    List<Map<String, Object>> getDialectProgress(Long userId);
    
    List<Map<String, Object>> getLearningCalendar(Long userId, String month);
    
    Map<String, Object> getImprovementData(Long userId);

    Map<String, Object> getRadarData(Long userId);

    Map<String, Object> getWeaknessAnalysis(Long userId);
}
