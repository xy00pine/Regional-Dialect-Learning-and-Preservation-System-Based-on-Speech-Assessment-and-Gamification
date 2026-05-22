package com.dialect.service.impl;

import com.dialect.mapper.PronunciationAttemptMapper;
import com.dialect.mapper.QuizRecordMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.entity.User;
import com.dialect.service.LeaderboardService;
import com.dialect.vo.LeaderboardVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class LeaderboardServiceImpl implements LeaderboardService {

    private static final int RANK_LIMIT = 50;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PronunciationAttemptMapper attemptMapper;

    @Autowired
    private QuizRecordMapper quizRecordMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    private static final String WEEKLY_LB_KEY = "leaderboard:weekly";
    private static final String TOTAL_LB_KEY = "leaderboard:total";
    private static final String QUIZ_WEEKLY_LB_KEY = "leaderboard:quiz:weekly";
    private static final String QUIZ_TOTAL_LB_KEY = "leaderboard:quiz:total";
    private static final long LB_TTL_MINUTES = 10;

    @Override
    @SuppressWarnings("unchecked")
    public List<LeaderboardVO> getWeeklyLeaderboard(Long currentUserId, String dialect) {
        String key = WEEKLY_LB_KEY;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                List<LeaderboardVO> result = (List<LeaderboardVO>) cached;
                markCurrentUser(result, currentUserId);
                return result;
            }
        } catch (Exception e) {
            log.warn("Redis缓存读取失败: {}", e.getMessage());
        }

        LocalDateTime weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
        LocalDateTime weekEnd = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(23, 59, 59);

        List<Map<String, Object>> ranking = attemptMapper.findWeeklyScoreRanking(weekStart, weekEnd, RANK_LIMIT);
        List<LeaderboardVO> result = buildLeaderboardFromAgg(ranking, currentUserId);
        cacheResult(key, result);
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<LeaderboardVO> getTotalLeaderboard(Long currentUserId, String dialect) {
        String key = TOTAL_LB_KEY;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                List<LeaderboardVO> result = (List<LeaderboardVO>) cached;
                markCurrentUser(result, currentUserId);
                return result;
            }
        } catch (Exception e) {
            log.warn("Redis缓存读取失败: {}", e.getMessage());
        }

        List<Map<String, Object>> ranking = attemptMapper.findTotalScoreRanking(RANK_LIMIT);
        List<LeaderboardVO> result = buildLeaderboardFromAgg(ranking, currentUserId);
        cacheResult(key, result);
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<LeaderboardVO> getQuizWeeklyLeaderboard(Long currentUserId, String dialect) {
        String key = QUIZ_WEEKLY_LB_KEY;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                List<LeaderboardVO> result = (List<LeaderboardVO>) cached;
                markCurrentUser(result, currentUserId);
                return result;
            }
        } catch (Exception e) {
            log.warn("Redis缓存读取失败: {}", e.getMessage());
        }

        LocalDateTime weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
        LocalDateTime weekEnd = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(23, 59, 59);

        List<Map<String, Object>> ranking = quizRecordMapper.findWeeklyScoreRanking(weekStart, weekEnd, RANK_LIMIT);
        List<LeaderboardVO> result = buildLeaderboardFromAgg(ranking, currentUserId);
        cacheResult(key, result);
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<LeaderboardVO> getQuizTotalLeaderboard(Long currentUserId, String dialect) {
        String key = QUIZ_TOTAL_LB_KEY;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                List<LeaderboardVO> result = (List<LeaderboardVO>) cached;
                markCurrentUser(result, currentUserId);
                return result;
            }
        } catch (Exception e) {
            log.warn("Redis缓存读取失败: {}", e.getMessage());
        }

        List<Map<String, Object>> ranking = quizRecordMapper.findTotalScoreRanking(RANK_LIMIT);
        List<LeaderboardVO> result = buildLeaderboardFromAgg(ranking, currentUserId);
        cacheResult(key, result);
        return result;
    }

    private void markCurrentUser(List<LeaderboardVO> list, Long currentUserId) {
        if (currentUserId == null) return;
        for (LeaderboardVO vo : list) {
            vo.setIsCurrentUser(currentUserId.equals(vo.getUserId()));
        }
    }

    private void cacheResult(String key, List<LeaderboardVO> result) {
        try {
            redisTemplate.opsForValue().set(key, result, LB_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("Redis缓存写入失败: {}", e.getMessage());
        }
    }

    private List<LeaderboardVO> buildLeaderboardFromAgg(List<Map<String, Object>> ranking, Long currentUserId) {
        List<LeaderboardVO> leaderboard = new ArrayList<>();
        Set<Long> userIds = ranking.stream()
                .map(r -> ((Number) r.get("user_id")).longValue())
                .collect(Collectors.toSet());
        if (currentUserId != null) {
            userIds.add(currentUserId);
        }

        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(userIds);
            for (User u : users) {
                userMap.put(u.getId(), u);
            }
        }

        Map<Long, Long> rankMap = new HashMap<>();
        for (int i = 0; i < ranking.size(); i++) {
            Long uid = ((Number) ranking.get(i).get("user_id")).longValue();
            rankMap.put(uid, (long) (i + 1));
        }

        for (Map<String, Object> row : ranking) {
            Long userId = ((Number) row.get("user_id")).longValue();
            int totalScore = row.get("total_score") != null ? ((Number) row.get("total_score")).intValue() : 0;
            int attemptCount = row.get("attempt_count") != null ? ((Number) row.get("attempt_count")).intValue() : 0;

            User user = userMap.get(userId);
            if (user == null) continue;

            LeaderboardVO vo = new LeaderboardVO();
            vo.setUserId(userId);
            vo.setUserCode(user.getUserCode());
            vo.setNickname(user.getNickname() != null ? user.getNickname() : "用户" + userId);
            vo.setAvatarUrl(user.getAvatarUrl());
            vo.setTotalScore(totalScore);
            vo.setChallengeCount(attemptCount);
            vo.setRank(rankMap.getOrDefault(userId, (long) (leaderboard.size() + 1)).intValue());
            vo.setIsCurrentUser(currentUserId != null && userId.equals(currentUserId));
            leaderboard.add(vo);
        }

        if (currentUserId != null && rankMap.get(currentUserId) == null) {
            User user = userMap.get(currentUserId);
            if (user != null) {
                LeaderboardVO vo = new LeaderboardVO();
                vo.setUserId(currentUserId);
                vo.setUserCode(user.getUserCode());
                vo.setNickname(user.getNickname() != null ? user.getNickname() : "用户" + currentUserId);
                vo.setAvatarUrl(user.getAvatarUrl());
                vo.setTotalScore(0);
                vo.setChallengeCount(0);
                vo.setRank(leaderboard.size() + 1);
                vo.setIsCurrentUser(true);
                leaderboard.add(vo);
            }
        }

        return leaderboard;
    }
}
