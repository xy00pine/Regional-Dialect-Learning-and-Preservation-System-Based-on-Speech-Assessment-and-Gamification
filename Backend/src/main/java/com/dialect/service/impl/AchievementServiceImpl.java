package com.dialect.service.impl;

import com.dialect.entity.Achievement;
import com.dialect.entity.User;
import com.dialect.entity.UserAchievement;
import com.dialect.mapper.AchievementMapper;
import com.dialect.mapper.UserAchievementMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.mapper.UserSentenceProgressMapper;
import com.dialect.service.AchievementService;
import com.dialect.vo.AchievementVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class AchievementServiceImpl implements AchievementService {
    
    @Autowired
    private AchievementMapper achievementMapper;
    
    @Autowired
    private UserAchievementMapper userAchievementMapper;
    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private UserSentenceProgressMapper sentenceProgressMapper;
    
    @Override
    public List<AchievementVO> getUserAchievements(Long userId) {
        List<Achievement> allAchievements = achievementMapper.selectList(
            new LambdaQueryWrapper<Achievement>().orderByAsc(Achievement::getSortOrder)
        );
        List<AchievementVO> result = new ArrayList<>();
        
        for (Achievement achievement : allAchievements) {
            AchievementVO vo = new AchievementVO();
            vo.setId(achievement.getId());
            vo.setCode(achievement.getCode());
            vo.setName(achievement.getName());
            vo.setDescription(achievement.getDescription());
            vo.setIconUrl(achievement.getIconUrl());
            vo.setCoinReward(achievement.getCoinReward());
            vo.setTargetProgress(achievement.getConditionValue());
            
            UserAchievement userAchievement = userAchievementMapper.findByUserAndAchievement(userId, achievement.getId());
            if (userAchievement != null) {
                vo.setUnlocked(userAchievement.getUnlocked() == 1);
                vo.setUnlockedAt(userAchievement.getUnlockedAt());
                vo.setProgress(userAchievement.getProgress());
            } else {
                vo.setUnlocked(false);
                vo.setProgress(0);
            }
            
            result.add(vo);
        }
        
        return result;
    }
    
    @Override
    public void checkAndUnlock(Long userId, String conditionType, int value) {
        List<Achievement> achievements = achievementMapper.findByConditionType(conditionType);
        
        for (Achievement achievement : achievements) {
            if (value >= achievement.getConditionValue()) {
                unlockAchievement(userId, achievement);
            }
        }
    }
    
    @Override
    public void updateProgress(Long userId, String conditionType, int increment) {
        List<Achievement> achievements = achievementMapper.findByConditionType(conditionType);
        
        for (Achievement achievement : achievements) {
            UserAchievement userAchievement = userAchievementMapper.findByUserAndAchievement(userId, achievement.getId());
            
            if (userAchievement == null) {
                userAchievement = new UserAchievement();
                userAchievement.setUserId(userId);
                userAchievement.setAchievementId(achievement.getId());
                userAchievement.setProgress(increment);
                userAchievement.setUnlocked(0);
                userAchievementMapper.insert(userAchievement);
            } else if (userAchievement.getUnlocked() == 0) {
                userAchievementMapper.incrementProgress(userId, achievement.getId());
                userAchievement.setProgress(userAchievement.getProgress() + increment);
            }
            
            if (userAchievement != null && userAchievement.getProgress() >= achievement.getConditionValue()) {
                unlockAchievement(userId, achievement);
            }
        }
    }
    
    @Override
    public void onScoreAchieved(Long userId, int score) {
        checkAndUnlock(userId, "score_high", score);
        updateProgress(userId, "score_count", 1);
    }
    
    @Override
    public void onVariantCollected(Long userId, String variant) {
        int distinctVariants = sentenceProgressMapper.countDistinctLearnedVariants(userId);

        List<Achievement> achievements = achievementMapper.findByConditionType("variant_collect");
        for (Achievement achievement : achievements) {
            UserAchievement userAchievement = userAchievementMapper.findByUserAndAchievement(userId, achievement.getId());

            if (userAchievement == null) {
                userAchievement = new UserAchievement();
                userAchievement.setUserId(userId);
                userAchievement.setAchievementId(achievement.getId());
                userAchievement.setProgress(distinctVariants);
                userAchievement.setUnlocked(0);
                userAchievementMapper.insert(userAchievement);
            } else if (userAchievement.getUnlocked() == 0) {
                userAchievement.setProgress(distinctVariants);
                userAchievementMapper.updateById(userAchievement);
            }

            if (distinctVariants >= achievement.getConditionValue()) {
                unlockAchievement(userId, achievement);
            }
        }
    }
    
    @Override
    public void onStreakDays(Long userId, int days) {
        checkAndUnlock(userId, "streak_days", days);
    }
    
    private void unlockAchievement(Long userId, Achievement achievement) {
        UserAchievement userAchievement = userAchievementMapper.findByUserAndAchievement(userId, achievement.getId());
        
        if (userAchievement != null && userAchievement.getUnlocked() == 1) {
            return;
        }
        
        if (userAchievement == null) {
            userAchievement = new UserAchievement();
            userAchievement.setUserId(userId);
            userAchievement.setAchievementId(achievement.getId());
            userAchievement.setProgress(achievement.getConditionValue());
            userAchievement.setUnlocked(1);
            userAchievement.setUnlockedAt(LocalDateTime.now());
            userAchievementMapper.insert(userAchievement);
        } else {
            userAchievement.setUnlocked(1);
            userAchievement.setUnlockedAt(LocalDateTime.now());
            if (userAchievement.getProgress() < achievement.getConditionValue()) {
                userAchievement.setProgress(achievement.getConditionValue());
            }
            userAchievementMapper.updateById(userAchievement);
        }
        
        if (achievement.getCoinReward() > 0) {
            User user = userMapper.selectById(userId);
            if (user != null) {
                userMapper.addCoin(userId, achievement.getCoinReward());
            }
        }
        
        log.info("用户 {} 解锁成就: {} (奖励{}方言币)", userId, achievement.getName(), achievement.getCoinReward());
    }
}
