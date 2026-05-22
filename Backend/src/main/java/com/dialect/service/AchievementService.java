package com.dialect.service;

import com.dialect.vo.AchievementVO;

import java.util.List;

public interface AchievementService {
    
    List<AchievementVO> getUserAchievements(Long userId);
    
    void checkAndUnlock(Long userId, String conditionType, int value);
    
    void updateProgress(Long userId, String conditionType, int increment);
    
    void onScoreAchieved(Long userId, int score);
    
    void onVariantCollected(Long userId, String variant);
    
    void onStreakDays(Long userId, int days);
}
