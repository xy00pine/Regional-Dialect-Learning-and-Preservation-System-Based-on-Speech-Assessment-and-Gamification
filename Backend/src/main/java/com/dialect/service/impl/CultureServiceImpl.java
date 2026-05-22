package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.DialectCulture;
import com.dialect.entity.User;
import com.dialect.entity.UserCultureUnlock;
import com.dialect.mapper.DialectCultureMapper;
import com.dialect.mapper.UserCultureUnlockMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.service.CultureService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CultureServiceImpl implements CultureService {

    private static final int COIN_COST_PER_UNLOCK = 5;

    private final DialectCultureMapper cultureMapper;
    private final UserCultureUnlockMapper unlockMapper;
    private final UserMapper userMapper;

    @Override
    public Map<String, Object> getCultureDetail(Long id) {
        DialectCulture culture = cultureMapper.selectById(id);
        if (culture == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("exists", false);
            return result;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", culture.getId());
        map.put("category", culture.getCategory());
        map.put("title", culture.getTitle());
        map.put("videoUrl", culture.getVideoUrl());
        map.put("coverUrl", culture.getCoverUrl());
        map.put("isFree", culture.getIsFree());
        map.put("dialect", culture.getDialect());
        map.put("exists", true);
        return map;
    }

    @Override
    public List<Map<String, Object>> listCultures(Long userId, String dialect) {
        LambdaQueryWrapper<DialectCulture> q = new LambdaQueryWrapper<>();
        q.eq(DialectCulture::getDialect, dialect);
        q.orderByAsc(DialectCulture::getCategory);
        q.orderByAsc(DialectCulture::getSortOrder);
        List<DialectCulture> cultures = cultureMapper.selectList(q);

        Set<Long> unlockedSet = new HashSet<>();
        if (userId != null) {
            List<UserCultureUnlock> unlocks = unlockMapper.selectList(
                    new LambdaQueryWrapper<UserCultureUnlock>()
                            .eq(UserCultureUnlock::getUserId, userId)
            );
            for (UserCultureUnlock unlock : unlocks) {
                unlockedSet.add(unlock.getCultureId());
            }
        }

        return cultures.stream().map(culture -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", culture.getId());
            map.put("category", culture.getCategory());
            map.put("title", culture.getTitle());
            map.put("videoUrl", culture.getVideoUrl());
            map.put("coverUrl", culture.getCoverUrl());
            map.put("isFree", culture.getIsFree());
            boolean canWatch = unlockedSet.contains(culture.getId()) || culture.getIsFree() == 1;
            map.put("unlocked", canWatch ? 1 : 0);
            map.put("canWatch", canWatch);
            return map;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> unlockWithCoin(Long userId, Long cultureId) {
        UserCultureUnlock existingUnlock = unlockMapper.selectOne(
                new LambdaQueryWrapper<UserCultureUnlock>()
                        .eq(UserCultureUnlock::getUserId, userId)
                        .eq(UserCultureUnlock::getCultureId, cultureId)
        );

        if (existingUnlock != null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "该视频已解锁");
            return result;
        }

        DialectCulture culture = cultureMapper.selectById(cultureId);
        if (culture == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "视频不存在");
            return result;
        }

        if (culture.getIsFree() == 1) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "该视频为免费视频，无需解锁");
            return result;
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "用户不存在");
            return result;
        }

        if (user.getCoin() == null || user.getCoin() < COIN_COST_PER_UNLOCK) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "方言币不足，需要 " + COIN_COST_PER_UNLOCK + " 个币");
            result.put("requiredCoin", COIN_COST_PER_UNLOCK);
            result.put("currentCoin", user.getCoin());
            return result;
        }

        userMapper.addCoin(userId, -COIN_COST_PER_UNLOCK);

        UserCultureUnlock unlock = new UserCultureUnlock();
        unlock.setUserId(userId);
        unlock.setDialect(culture.getDialect());
        unlock.setCultureId(cultureId);
        unlock.setUnlocked(1);
        unlock.setUnlockedAt(LocalDateTime.now());
        unlockMapper.insert(unlock);

        Map<String, Object> cultureMap = new LinkedHashMap<>();
        cultureMap.put("id", culture.getId());
        cultureMap.put("title", culture.getTitle());
        cultureMap.put("category", culture.getCategory());
        cultureMap.put("videoUrl", culture.getVideoUrl());
        cultureMap.put("coverUrl", culture.getCoverUrl());

        User updatedUser = userMapper.selectById(userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "解锁成功！");
        result.put("culture", cultureMap);
        result.put("remainingCoin", updatedUser != null ? updatedUser.getCoin() : 0);
        return result;
    }

    @Override
    public Map<String, Object> getProgress(Long userId, String dialect) {
        int total = cultureMapper.selectCount(
                new LambdaQueryWrapper<DialectCulture>()
                        .eq(DialectCulture::getDialect, dialect)
        ).intValue();

        int freeCount = cultureMapper.selectCount(
                new LambdaQueryWrapper<DialectCulture>()
                        .eq(DialectCulture::getDialect, dialect)
                        .eq(DialectCulture::getIsFree, 1)
        ).intValue();

        int unlockedCount = 0;
        if (userId != null) {
            unlockedCount = unlockMapper.selectCount(
                    new LambdaQueryWrapper<UserCultureUnlock>()
                            .eq(UserCultureUnlock::getUserId, userId)
                            .eq(UserCultureUnlock::getDialect, dialect)
            ).intValue();
        }

        User user = userMapper.selectById(userId);
        int currentCoin = (user != null && user.getCoin() != null) ? user.getCoin() : 0;

        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("total", total);
        progress.put("freeCount", freeCount);
        progress.put("unlockedCount", unlockedCount);
        progress.put("currentCoin", currentCoin);
        return progress;
    }
}
