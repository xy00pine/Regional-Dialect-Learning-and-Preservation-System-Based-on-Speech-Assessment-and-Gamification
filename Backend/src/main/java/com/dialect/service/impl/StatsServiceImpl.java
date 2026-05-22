package com.dialect.service.impl;

import com.dialect.entity.PronunciationAttempt;
import com.dialect.entity.User;
import com.dialect.entity.UserSentenceProgress;
import com.dialect.mapper.PronunciationAttemptMapper;
import com.dialect.mapper.UserSentenceProgressMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final PronunciationAttemptMapper attemptMapper;
    private final UserSentenceProgressMapper progressMapper;
    private final UserMapper userMapper;

    @Override
    public Map<String, Object> getLearningOverview(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        
        User user = userMapper.selectById(userId);
        if (user == null) {
            return result;
        }
        
        result.put("totalLearnDays", user.getTotalLearnDays());
        result.put("totalSentences", user.getTotalSentences());
        result.put("streakDays", user.getStreakDays());
        result.put("coin", user.getCoin());
        
        List<PronunciationAttempt> attempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
        );
        
        int totalAttempts = attempts.size();
        int totalScore = attempts.stream().mapToInt(PronunciationAttempt::getScore).sum();
        double avgScore = totalAttempts > 0 ? (double) totalScore / totalAttempts : 0;
        
        result.put("totalAttempts", totalAttempts);
        result.put("avgScore", Math.round(avgScore * 10) / 10.0);
        
        int excellentCount = (int) attempts.stream().filter(a -> a.getScore() >= 80).count();
        result.put("excellentCount", excellentCount);
        
        int mfccTotal = attempts.stream()
            .filter(a -> a.getMfccScore() != null)
            .mapToInt(PronunciationAttempt::getMfccScore)
            .sum();
        int mfccCount = (int) attempts.stream().filter(a -> a.getMfccScore() != null).count();
        double avgMfcc = mfccCount > 0 ? (double) mfccTotal / mfccCount : 0;
        
        int f0Total = attempts.stream()
            .filter(a -> a.getF0Score() != null)
            .mapToInt(PronunciationAttempt::getF0Score)
            .sum();
        int f0Count = (int) attempts.stream().filter(a -> a.getF0Score() != null).count();
        double avgF0 = f0Count > 0 ? (double) f0Total / f0Count : 0;
        
        result.put("avgMfccScore", Math.round(avgMfcc * 10) / 10.0);
        result.put("avgF0Score", Math.round(avgF0 * 10) / 10.0);
        
        return result;
    }

    @Override
    public List<Map<String, Object>> getScoreTrend(Long userId, int days) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        
        List<Map<String, Object>> dailyStats = attemptMapper.findDailyScoreHistory(userId, days);
        
        Map<String, Map<String, Object>> statsMap = new LinkedHashMap<>();
        for (Map<String, Object> stat : dailyStats) {
            Object dateObj = stat.get("date");
            String dateKey = dateObj != null ? dateObj.toString() : LocalDate.now().toString();
            statsMap.put(dateKey, stat);
        }
        
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd");
        for (int i = days - 1; i >= 0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            String dateStr = date.toString();
            String displayDate = date.format(formatter);
            
            Map<String, Object> dayData = new LinkedHashMap<>();
            dayData.put("date", displayDate);
            dayData.put("fullDate", dateStr);
            
            if (statsMap.containsKey(dateStr)) {
                Map<String, Object> stat = statsMap.get(dateStr);
                dayData.put("avgScore", stat.get("avg_score"));
                dayData.put("avgMfccScore", stat.get("avg_mfcc_score"));
                dayData.put("avgF0Score", stat.get("avg_f0_score"));
                dayData.put("attemptCount", stat.get("attempt_count"));
            } else {
                dayData.put("avgScore", 0);
                dayData.put("avgMfccScore", 0);
                dayData.put("avgF0Score", 0);
                dayData.put("attemptCount", 0);
            }
            
            result.add(dayData);
        }
        
        return result;
    }

    @Override
    public List<Map<String, Object>> getDialectProgress(Long userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        List<UserSentenceProgress> progressList = progressMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserSentenceProgress>()
                .eq(UserSentenceProgress::getUserId, userId)
        );
        
        Map<String, Map<String, Integer>> dialectStats = new LinkedHashMap<>();
        
        for (UserSentenceProgress progress : progressList) {
            String dialect = progress.getDialect();
            dialectStats.computeIfAbsent(dialect, k -> {
                Map<String, Integer> stats = new LinkedHashMap<>();
                stats.put("total", 0);
                stats.put("learned", 0);
                stats.put("totalScore", 0);
                stats.put("scoreCount", 0);
                return stats;
            });
            
            Map<String, Integer> stats = dialectStats.get(dialect);
            stats.put("total", stats.get("total") + 1);
            if (progress.getLearned() == 1) {
                stats.put("learned", stats.get("learned") + 1);
            }
            if (progress.getEvaluationScore() != null) {
                stats.put("totalScore", stats.get("totalScore") + progress.getEvaluationScore());
                stats.put("scoreCount", stats.get("scoreCount") + 1);
            }
        }
        
        Map<String, String> dialectNames = new LinkedHashMap<>();
        dialectNames.put("henan", "河南话");
        dialectNames.put("sichuan", "四川话");
        dialectNames.put("wuyu", "吴语");
        dialectNames.put("yueyu", "粤语");
        
        for (Map.Entry<String, Map<String, Integer>> entry : dialectStats.entrySet()) {
            String dialect = entry.getKey();
            Map<String, Integer> stats = entry.getValue();
            
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("dialect", dialect);
            item.put("dialectName", dialectNames.getOrDefault(dialect, dialect));
            item.put("total", stats.get("total"));
            item.put("learned", stats.get("learned"));
            
            int progressPercent = stats.get("total") > 0 
                ? (int) ((double) stats.get("learned") / stats.get("total") * 100) 
                : 0;
            item.put("progressPercent", progressPercent);
            
            double avgScore = stats.get("scoreCount") > 0 
                ? (double) stats.get("totalScore") / stats.get("scoreCount") 
                : 0;
            item.put("avgScore", Math.round(avgScore * 10) / 10.0);
            
            result.add(item);
        }
        
        return result;
    }

    @Override
    public List<Map<String, Object>> getLearningCalendar(Long userId, String month) {
        List<Map<String, Object>> result = new ArrayList<>();
        
        LocalDate startOfMonth = LocalDate.parse(month + "-01");
        LocalDate endOfMonth = startOfMonth.plusMonths(1).minusDays(1);
        
        LocalDateTime startDateTime = startOfMonth.atStartOfDay();
        LocalDateTime endDateTime = endOfMonth.plusDays(1).atStartOfDay();
        
        List<PronunciationAttempt> attempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
                .ge(PronunciationAttempt::getCreateTime, startDateTime)
                .lt(PronunciationAttempt::getCreateTime, endDateTime)
        );
        
        Map<LocalDate, Integer> dayCountMap = new LinkedHashMap<>();
        for (PronunciationAttempt attempt : attempts) {
            LocalDate date = attempt.getCreateTime().toLocalDate();
            dayCountMap.merge(date, 1, Integer::sum);
        }
        
        LocalDate today = LocalDate.now();
        for (LocalDate date = startOfMonth; !date.isAfter(endOfMonth); date = date.plusDays(1)) {
            Map<String, Object> dayData = new LinkedHashMap<>();
            dayData.put("date", date.toString());
            dayData.put("day", date.getDayOfMonth());
            dayData.put("count", dayCountMap.getOrDefault(date, 0));
            dayData.put("isToday", date.equals(today));
            dayData.put("isFuture", date.isAfter(today));
            result.add(dayData);
        }
        
        return result;
    }

    @Override
    public Map<String, Object> getImprovementData(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        
        List<PronunciationAttempt> recentAttempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
                .orderByDesc(PronunciationAttempt::getCreateTime)
                .last("LIMIT 20")
        );
        
        if (recentAttempts.size() < 2) {
            result.put("hasData", false);
            result.put("message", "数据不足，请继续学习");
            return result;
        }
        
        int halfSize = recentAttempts.size() / 2;
        
        double recentAvg = recentAttempts.stream()
            .limit(halfSize)
            .mapToInt(PronunciationAttempt::getScore)
            .average()
            .orElse(0);
        
        double previousAvg = recentAttempts.stream()
            .skip(halfSize)
            .mapToInt(PronunciationAttempt::getScore)
            .average()
            .orElse(0);
        
        double scoreImprovement = previousAvg > 0 
            ? ((recentAvg - previousAvg) / previousAvg) * 100 
            : 0;
        
        result.put("hasData", true);
        result.put("recentAvgScore", Math.round(recentAvg * 10) / 10.0);
        result.put("previousAvgScore", Math.round(previousAvg * 10) / 10.0);
        result.put("scoreImprovement", Math.round(scoreImprovement * 10) / 10.0);
        
        double recentMfcc = recentAttempts.stream()
            .limit(halfSize)
            .filter(a -> a.getMfccScore() != null)
            .mapToInt(PronunciationAttempt::getMfccScore)
            .average()
            .orElse(0);
        
        double previousMfcc = recentAttempts.stream()
            .skip(halfSize)
            .filter(a -> a.getMfccScore() != null)
            .mapToInt(PronunciationAttempt::getMfccScore)
            .average()
            .orElse(0);
        
        double mfccImprovement = previousMfcc > 0 
            ? ((recentMfcc - previousMfcc) / previousMfcc) * 100 
            : 0;
        
        result.put("recentMfccScore", Math.round(recentMfcc * 10) / 10.0);
        result.put("previousMfccScore", Math.round(previousMfcc * 10) / 10.0);
        result.put("mfccImprovement", Math.round(mfccImprovement * 10) / 10.0);
        
        double recentF0 = recentAttempts.stream()
            .limit(halfSize)
            .filter(a -> a.getF0Score() != null)
            .mapToInt(PronunciationAttempt::getF0Score)
            .average()
            .orElse(0);
        
        double previousF0 = recentAttempts.stream()
            .skip(halfSize)
            .filter(a -> a.getF0Score() != null)
            .mapToInt(PronunciationAttempt::getF0Score)
            .average()
            .orElse(0);
        
        double f0Improvement = previousF0 > 0 
            ? ((recentF0 - previousF0) / previousF0) * 100 
            : 0;
        
        result.put("recentF0Score", Math.round(recentF0 * 10) / 10.0);
        result.put("previousF0Score", Math.round(previousF0 * 10) / 10.0);
        result.put("f0Improvement", Math.round(f0Improvement * 10) / 10.0);
        
        String trend;
        if (scoreImprovement > 5) {
            trend = "up";
        } else if (scoreImprovement < -5) {
            trend = "down";
        } else {
            trend = "stable";
        }
        result.put("trend", trend);
        
        return result;
    }

    @Override
    public Map<String, Object> getRadarData(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();

        List<PronunciationAttempt> attempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
        );

        double avgMfcc = attempts.stream()
            .filter(a -> a.getMfccScore() != null)
            .mapToInt(PronunciationAttempt::getMfccScore)
            .average().orElse(0);
        double avgF0 = attempts.stream()
            .filter(a -> a.getF0Score() != null)
            .mapToInt(PronunciationAttempt::getF0Score)
            .average().orElse(0);
        double avgScore = attempts.stream()
            .mapToInt(PronunciationAttempt::getScore)
            .average().orElse(0);

        User user = userMapper.selectById(userId);
        int totalSentences = user != null && user.getTotalSentences() != null ? user.getTotalSentences() : 0;
        int streakDays = user != null && user.getStreakDays() != null ? user.getStreakDays() : 0;

        List<UserSentenceProgress> progressList = progressMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserSentenceProgress>()
                .eq(UserSentenceProgress::getUserId, userId)
        );
        long variantCount = progressList.stream()
            .filter(p -> p.getLearned() == 1)
            .map(UserSentenceProgress::getVariant)
            .distinct()
            .count();

        result.put("dimensions", java.util.Arrays.asList("发音准确度", "声调准确度", "流利度", "综合评分", "学习广度", "学习坚持"));
        result.put("values", java.util.Arrays.asList(
            Math.round(avgMfcc), Math.round(avgF0), Math.round(avgScore * 0.9),
            Math.round(avgScore), Math.min(100, (int)(variantCount * 15)), Math.min(100, streakDays * 5)
        ));
        result.put("avgMfccScore", Math.round(avgMfcc * 10) / 10.0);
        result.put("avgF0Score", Math.round(avgF0 * 10) / 10.0);
        result.put("avgScore", Math.round(avgScore * 10) / 10.0);
        result.put("variantCount", variantCount);
        result.put("streakDays", streakDays);

        return result;
    }

    @Override
    public Map<String, Object> getWeaknessAnalysis(Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();

        List<PronunciationAttempt> recentAttempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
                .orderByDesc(PronunciationAttempt::getCreateTime)
                .last("LIMIT 10")
        );

        if (recentAttempts.isEmpty()) {
            result.put("hasData", false);
            result.put("message", "暂无评测数据");
            result.put("suggestions", Collections.singletonList("开始学习，获取个性化建议"));
            return result;
        }

        double avgMfcc = recentAttempts.stream()
            .filter(a -> a.getMfccScore() != null)
            .mapToInt(PronunciationAttempt::getMfccScore)
            .average().orElse(0);
        double avgF0 = recentAttempts.stream()
            .filter(a -> a.getF0Score() != null)
            .mapToInt(PronunciationAttempt::getF0Score)
            .average().orElse(0);
        double avgScore = recentAttempts.stream()
            .mapToInt(PronunciationAttempt::getScore)
            .average().orElse(0);

        List<String> weaknesses = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        Map<String, Integer> dimensionScores = new LinkedHashMap<>();

        dimensionScores.put("mfccScore", (int) avgMfcc);
        dimensionScores.put("f0Score", (int) avgF0);
        dimensionScores.put("overallScore", (int) avgScore);

        if (avgMfcc < 60) {
            weaknesses.add("发音准确度");
            suggestions.add("重点练习发音准确度，多听标准音频逐字模仿");
        } else if (avgMfcc < 75) {
            weaknesses.add("发音准确度(待提升)");
            suggestions.add("发音准确度有提升空间，注意口型和舌位细节");
        }

        if (avgF0 < 60) {
            weaknesses.add("声调准确度");
            suggestions.add("声调偏差较大，建议先听辨声调再跟读练习");
        } else if (avgF0 < 75) {
            weaknesses.add("声调准确度(待提升)");
            suggestions.add("声调基本正确，注意升降调的细微变化");
        }

        if (avgScore < 55) {
            weaknesses.add("综合评分");
            suggestions.add("综合水平需要提升，建议从简单例句开始反复练习");
        }

        if (weaknesses.isEmpty()) {
            weaknesses.add("无明显弱项");
            suggestions.add("表现优秀！尝试挑战更难的方言变体");
        }

        String weakestDimension = "mfccScore";
        int weakestScore = (int) avgMfcc;
        if (avgF0 < weakestScore) {
            weakestDimension = "f0Score";
            weakestScore = (int) avgF0;
        }

        result.put("hasData", true);
        result.put("weaknesses", weaknesses);
        result.put("suggestions", suggestions);
        result.put("dimensionScores", dimensionScores);
        result.put("weakestDimension", weakestDimension);
        result.put("weakestScore", weakestScore);
        result.put("reviewFocus", weakestDimension.equals("f0Score") ? "声调练习" : "发音准确度练习");

        return result;
    }
}
