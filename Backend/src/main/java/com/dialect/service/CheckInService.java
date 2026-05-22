package com.dialect.service;

import java.util.Map;

public interface CheckInService {
    
    void recordLearning(Long userId);
    
    int getTotalLearnDays(Long userId);
    
    int getStreakDays(Long userId);

    Map<String, Object> checkIn(Long userId);

    Map<String, Object> getCheckInStatus(Long userId);
}
