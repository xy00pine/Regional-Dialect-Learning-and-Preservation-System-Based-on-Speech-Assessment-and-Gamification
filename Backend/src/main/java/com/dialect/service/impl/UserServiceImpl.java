package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.Achievement;
import com.dialect.entity.User;
import com.dialect.entity.UserAchievement;
import com.dialect.mapper.AchievementMapper;
import com.dialect.mapper.UserAchievementMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final AchievementMapper achievementMapper;
    private final UserAchievementMapper userAchievementMapper;
    
    private static final String CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final Random RANDOM = new Random();
    
    private String generateUserCode() {
        int length = 8 + RANDOM.nextInt(9);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        }
        return sb.toString();
    }
    
    private String generateUniqueUserCode() {
        String code;
        int attempts = 0;
        do {
            code = generateUserCode();
            User existing = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUserCode, code));
            if (existing == null) {
                return code;
            }
            attempts++;
        } while (attempts < 10);
        return generateUserCode();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User getOrCreateByOpenId(String openId) {
        User u = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getOpenId, openId));
        if (u != null) return u;
        User n = new User();
        n.setOpenId(openId);
        n.setUserCode(generateUniqueUserCode());
        n.setNickname("方言学员");
        n.setCoin(10);
        n.setTotalLearnDays(0);
        n.setStreakDays(0);
        userMapper.insert(n);
        return n;
    }

    @Override
    public User getById(Long userId) {
        return userMapper.selectById(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateById(User user) {
        userMapper.updateById(user);
    }

    @Override
    public void addCoin(Long userId, int delta) {
        userMapper.addCoin(userId, delta);
    }

    @Override
    public Map<String, Object> getProfile(Long userId) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("check_in_days", 0);
        res.put("badge_count", 0);
        res.put("level", 1);
        res.put("level_name", "Lv.1 语言学徒");
        if (userId == null) {
            res.put("id", null);
            res.put("user_code", null);
            res.put("nickname", "方言学员");
            res.put("avatar_url", null);
            res.put("coin", 0);
            return res;
        }
        User u = userMapper.selectById(userId);
        if (u == null) return res;
        res.put("id", u.getId());
        res.put("user_code", u.getUserCode());
        res.put("nickname", u.getNickname() != null ? u.getNickname() : "方言学员");
        res.put("avatar_url", u.getAvatarUrl());
        res.put("coin", u.getCoin() != null ? u.getCoin() : 0);
        res.put("check_in_days", u.getTotalLearnDays() != null ? u.getTotalLearnDays() : 0);
        res.put("streak_days", u.getStreakDays() != null ? u.getStreakDays() : 0);

        long badgeCount = userAchievementMapper.selectCount(
            new LambdaQueryWrapper<UserAchievement>()
                .eq(UserAchievement::getUserId, userId)
                .eq(UserAchievement::getUnlocked, 1)
        );
        res.put("badge_count", (int) badgeCount);

        return res;
    }

    @Override
    public List<Map<String, Object>> getBadges(Long userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (userId == null) return list;

        List<Achievement> allAchievements = achievementMapper.selectList(
            new LambdaQueryWrapper<Achievement>().orderByAsc(Achievement::getSortOrder)
        );

        for (Achievement achievement : allAchievements) {
            UserAchievement ua = userAchievementMapper.findByUserAndAchievement(userId, achievement.getId());
            boolean unlocked = ua != null && ua.getUnlocked() == 1;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", achievement.getId());
            m.put("name", achievement.getName());
            m.put("icon", unlocked ? "🏆" : "🔒");
            m.put("unlocked", unlocked);
            m.put("description", achievement.getDescription());
            m.put("coinReward", achievement.getCoinReward());
            list.add(m);
        }

        return list;
    }

    @Override
    public int getUnreadCount(Long userId) {
        return 0;
    }

    @Override
    public boolean checkNicknameExists(String nickname) {
        if (nickname == null || nickname.trim().isEmpty()) {
            return false;
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getNickname, nickname.trim()));
        return user != null;
    }
}
