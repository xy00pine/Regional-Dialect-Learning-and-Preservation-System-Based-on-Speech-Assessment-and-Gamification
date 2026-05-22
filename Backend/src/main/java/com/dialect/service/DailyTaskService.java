package com.dialect.service;

import com.dialect.entity.DailyTask;
import com.dialect.entity.UserDailyTask;

import java.util.List;
import java.util.Map;

public interface DailyTaskService {

    List<Map<String, Object>> getTodayTasks(Long userId);

    boolean claimReward(Long userId, Long taskId);

    void progressTask(Long userId, String taskCode, int delta);
}
