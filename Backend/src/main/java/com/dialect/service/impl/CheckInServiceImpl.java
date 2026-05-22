package com.dialect.service.impl;

import com.dialect.entity.User;
import com.dialect.mapper.UserMapper;
import com.dialect.service.AchievementService;
import com.dialect.service.CheckInService;
import com.dialect.service.DailyTaskService;
import com.dialect.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class CheckInServiceImpl implements CheckInService {

    private final UserMapper userMapper;
    private final UserService userService;
    private final DailyTaskService dailyTaskService;
    private final AchievementService achievementService;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    public CheckInServiceImpl(UserMapper userMapper, UserService userService, DailyTaskService dailyTaskService, AchievementService achievementService) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.dailyTaskService = dailyTaskService;
        this.achievementService = achievementService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordLearning(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        
        LocalDate today = LocalDate.now();
        LocalDate lastLearnDate = user.getLastLearnDate();
        
        if (lastLearnDate == null || !lastLearnDate.equals(today)) {
            int currentTotalDays = user.getTotalLearnDays() != null ? user.getTotalLearnDays() : 0;
            user.setTotalLearnDays(currentTotalDays + 1);
            
            if (lastLearnDate == null) {
                user.setStreakDays(1);
            } else {
                long daysDiff = ChronoUnit.DAYS.between(lastLearnDate, today);
                if (daysDiff == 1) {
                    int currentStreak = user.getStreakDays() != null ? user.getStreakDays() : 0;
                    user.setStreakDays(currentStreak + 1);
                } else if (daysDiff > 1) {
                    user.setStreakDays(1);
                }
            }
            
            user.setLastLearnDate(today);
            userMapper.updateById(user);

            try {
                achievementService.onStreakDays(userId, user.getStreakDays());
            } catch (Exception e) {
                log.warn("成就触发失败: {}", e.getMessage());
            }
        }
    }

    @Override
    public int getTotalLearnDays(Long userId) {
        User user = userMapper.selectById(userId);
        return user != null && user.getTotalLearnDays() != null ? user.getTotalLearnDays() : 0;
    }

    @Override
    public int getStreakDays(Long userId) {
        User user = userMapper.selectById(userId);
        return user != null && user.getStreakDays() != null ? user.getStreakDays() : 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> checkIn(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            Map<String, Object> result = new HashMap<>();
            result.put("success", false);
            result.put("message", "用户不存在");
            return result;
        }

        LocalDate today = LocalDate.now();
        String redisKey = "checkin:" + userId + ":" + today;

        try {
            if (redisTemplate != null) {
                Boolean alreadyChecked = redisTemplate.hasKey(redisKey);
                if (alreadyChecked != null && alreadyChecked) {
                    Map<String, Object> result = new HashMap<>();
                    result.put("success", false);
                    result.put("message", "今日已签到");
                    result.put("checkedIn", true);
                    result.put("streakDays", user.getStreakDays());
                    return result;
                }
            }
        } catch (Exception e) {
            log.warn("Redis读取失败: {}", e.getMessage());
        }

        recordLearning(userId);
        user = userMapper.selectById(userId);

        int coinEarned = 2;
        int streakDays = user.getStreakDays() != null ? user.getStreakDays() : 1;
        if (streakDays >= 7) {
            coinEarned = 5;
        } else if (streakDays >= 3) {
            coinEarned = 3;
        }

        userService.addCoin(userId, coinEarned);
        dailyTaskService.progressTask(userId, "daily_checkin", 1);

        try {
            achievementService.onStreakDays(userId, streakDays);
        } catch (Exception e) {
            log.warn("成就触发失败: {}", e.getMessage());
        }

        try {
            if (redisTemplate != null) {
                redisTemplate.opsForValue().set(redisKey, "1", 1, TimeUnit.DAYS);
            }
        } catch (Exception e) {
            log.warn("Redis写入失败: {}", e.getMessage());
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("checkedIn", true);
        result.put("coinEarned", coinEarned);
        result.put("streakDays", streakDays);
        result.put("totalDays", user.getTotalLearnDays());
        log.info("用户{}签到成功, 连续{}天, 方言币+{}", userId, streakDays, coinEarned);
        return result;
    }

    @Override
    public Map<String, Object> getCheckInStatus(Long userId) {
        User user = userMapper.selectById(userId);
        Map<String, Object> result = new HashMap<>();

        if (user == null) {
            result.put("checkedIn", false);
            result.put("streakDays", 0);
            result.put("totalDays", 0);
            return result;
        }

        LocalDate today = LocalDate.now();
        String redisKey = "checkin:" + userId + ":" + today;
        boolean checkedIn = false;

        try {
            if (redisTemplate != null) {
                Boolean exists = redisTemplate.hasKey(redisKey);
                checkedIn = exists != null && exists;
            }
        } catch (Exception e) {
            log.warn("Redis读取失败: {}", e.getMessage());
        }

        result.put("checkedIn", checkedIn);
        result.put("streakDays", user.getStreakDays() != null ? user.getStreakDays() : 0);
        result.put("totalDays", user.getTotalLearnDays() != null ? user.getTotalLearnDays() : 0);
        return result;
    }
}
