package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.DailyTask;
import com.dialect.entity.UserDailyTask;
import com.dialect.mapper.DailyTaskMapper;
import com.dialect.mapper.UserDailyTaskMapper;
import com.dialect.service.DailyTaskService;
import com.dialect.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class DailyTaskServiceImpl implements DailyTaskService {

    private final DailyTaskMapper dailyTaskMapper;
    private final UserDailyTaskMapper userDailyTaskMapper;
    private final UserService userService;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public List<Map<String, Object>> getTodayTasks(Long userId) {
        LocalDate today = LocalDate.now();
        List<DailyTask> allTasks = dailyTaskMapper.selectList(
            new LambdaQueryWrapper<DailyTask>().eq(DailyTask::getIsActive, 1).orderByAsc(DailyTask::getSortOrder)
        );

        List<Map<String, Object>> result = new ArrayList<>();
        for (DailyTask task : allTasks) {
            UserDailyTask userTask = getOrCreateUserTask(userId, task.getId(), today);

            Map<String, Object> map = new HashMap<>();
            map.put("taskId", task.getId());
            map.put("taskCode", task.getTaskCode());
            map.put("taskName", task.getTaskName());
            map.put("taskDesc", task.getTaskDesc());
            map.put("targetValue", task.getTargetValue());
            map.put("currentValue", userTask.getCurrentValue());
            map.put("coinReward", task.getCoinReward());
            map.put("icon", task.getIcon());
            map.put("isCompleted", userTask.getIsCompleted() == 1);
            map.put("isRewarded", userTask.getIsRewarded() == 1);
            result.add(map);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean claimReward(Long userId, Long taskId) {
        LocalDate today = LocalDate.now();
        UserDailyTask userTask = getOrCreateUserTask(userId, taskId, today);

        if (userTask.getIsCompleted() != 1 || userTask.getIsRewarded() == 1) {
            return false;
        }

        DailyTask task = dailyTaskMapper.selectById(taskId);
        if (task == null) return false;

        userTask.setIsRewarded(1);
        userDailyTaskMapper.updateById(userTask);

        userService.addCoin(userId, task.getCoinReward());

        try {
            if (redisTemplate != null) {
                String key = "daily_task:" + userId + ":" + today;
                redisTemplate.delete(key);
            }
        } catch (Exception e) {
            log.warn("Redis缓存清除失败: {}", e.getMessage());
        }

        log.info("用户{}领取每日任务奖励: 任务{}, 方言币+{}", userId, task.getTaskName(), task.getCoinReward());
        return true;
    }

    @Override
    public void progressTask(Long userId, String taskCode, int delta) {
        LocalDate today = LocalDate.now();

        DailyTask task = dailyTaskMapper.selectOne(
            new LambdaQueryWrapper<DailyTask>().eq(DailyTask::getTaskCode, taskCode)
        );
        if (task == null || task.getIsActive() != 1) return;

        UserDailyTask userTask = getOrCreateUserTask(userId, task.getId(), today);

        if (userTask.getIsCompleted() == 1) return;

        int newValue = userTask.getCurrentValue() + delta;
        userTask.setCurrentValue(newValue);

        if (newValue >= task.getTargetValue()) {
            userTask.setIsCompleted(1);
            userTask.setCompletedAt(LocalDateTime.now());
        }

        userDailyTaskMapper.updateById(userTask);

        try {
            if (redisTemplate != null) {
                String key = "daily_task:" + userId + ":" + today;
                redisTemplate.delete(key);
            }
        } catch (Exception e) {
            log.warn("Redis缓存清除失败: {}", e.getMessage());
        }
    }

    private UserDailyTask getOrCreateUserTask(Long userId, Long taskId, LocalDate date) {
        UserDailyTask userTask = userDailyTaskMapper.selectOne(
            new LambdaQueryWrapper<UserDailyTask>()
                .eq(UserDailyTask::getUserId, userId)
                .eq(UserDailyTask::getTaskId, taskId)
                .eq(UserDailyTask::getTaskDate, date)
        );

        if (userTask == null) {
            userTask = new UserDailyTask();
            userTask.setUserId(userId);
            userTask.setTaskId(taskId);
            userTask.setTaskDate(date);
            userTask.setCurrentValue(0);
            userTask.setIsCompleted(0);
            userTask.setIsRewarded(0);
            userDailyTaskMapper.insert(userTask);
        }
        return userTask;
    }
}
