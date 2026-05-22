package com.dialect.controller;

import com.dialect.common.FileValidator;
import com.dialect.common.Result;
import com.dialect.dto.PronunciationResultVO;
import com.dialect.entity.DialectLessonLevel;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.PronunciationAttempt;
import com.dialect.mapper.DialectLessonLevelMapper;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.PronunciationAttemptMapper;
import com.dialect.service.PronunciationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/pronunciation")
@RequiredArgsConstructor
public class PronunciationController {

    private final PronunciationService pronunciationService;
    private final PronunciationAttemptMapper attemptMapper;
    private final DialectSentenceMapper sentenceMapper;
    private final DialectLessonLevelMapper levelMapper;

    // 关卡发音评测（模块一早期接口）
    @PostMapping("/submit")
    public Result<PronunciationResultVO> submit(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "levelId 不能为空") Long levelId,
            @RequestParam(required = false) MultipartFile audio) throws IOException {
        if (audio != null && !audio.isEmpty()) {
            String err = FileValidator.validateAudio(audio);
            if (err != null) return Result.fail(err);
        }
        PronunciationResultVO vo = pronunciationService.submit(userId, levelId, audio);
        return Result.ok(vo);
    }

    // 例句发音评测 - 三层评测入口（声学+对字+语义）
    @PostMapping("/evaluate-sentence")
    public Result<PronunciationResultVO> evaluateSentence(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "sentenceId 不能为空") Long sentenceId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect,
            @RequestParam(required = false) String variant,
            @RequestParam(required = false) MultipartFile audio) throws IOException {
        if (audio != null && !audio.isEmpty()) {
            String err = FileValidator.validateAudio(audio);
            if (err != null) return Result.fail(err);
        }
        PronunciationResultVO vo = pronunciationService.submitSentenceEvaluation(userId, sentenceId, dialect, variant, audio);
        return Result.ok(vo);
    }

    // 查询异步增强评测结果（讯飞+豆包），前端轮询用
    @GetMapping("/enhanced-result")
    public Result<PronunciationResultVO> getEnhancedResult(@RequestParam @NotNull String evalId) {
        PronunciationResultVO vo = pronunciationService.getEnhancedResult(evalId);
        if (vo == null) {
            return Result.fail(202, "enhancement pending");
        }
        return Result.ok(vo);
    }
    
    // 评分历史（最近N天）
    @GetMapping("/history")
    public Result<List<PronunciationAttempt>> getScoreHistory(
            @RequestParam @NotNull Long userId,
            @RequestParam(defaultValue = "30") int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<PronunciationAttempt> attempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
                .ge(PronunciationAttempt::getCreateTime, since)
                .orderByDesc(PronunciationAttempt::getCreateTime)
                .last("LIMIT 200")
        );
        return Result.ok(attempts);
    }
    
    // 某例句的评分历史+进步率
    @GetMapping("/sentence-history")
    public Result<Map<String, Object>> getSentenceHistory(
            @RequestParam @NotNull Long userId,
            @RequestParam @NotNull Long sentenceId) {
        List<PronunciationAttempt> attempts = attemptMapper.findByUserAndSentence(userId, sentenceId, 10);
        Map<String, Object> bestInfo = attemptMapper.findBestScoreAndCount(userId, sentenceId);
        
        Map<String, Object> result = new HashMap<>();
        result.put("attempts", attempts);
        result.put("bestScore", bestInfo != null ? bestInfo.get("best_score") : 0);
        result.put("attemptCount", bestInfo != null ? bestInfo.get("attempt_count") : 0);
        
        // 最近两次对比算进步率
        if (attempts.size() >= 2) {
            int latestScore = attempts.get(0).getScore();
            int previousScore = attempts.get(1).getScore();
            double improvementRate = previousScore > 0 ? 
                ((double)(latestScore - previousScore) / previousScore) * 100 : 0;
            result.put("improvementRate", Math.round(improvementRate * 10) / 10.0);
        }
        
        return Result.ok(result);
    }
    
    // 评分趋势（折线图用）
    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> getScoreTrend(@RequestParam @NotNull Long userId) {
        List<Map<String, Object>> trend = attemptMapper.findAllScoresForTrend(userId);
        return Result.ok(trend);
    }

    // 待复习项 - 低分记录按优先级排序
    @GetMapping("/review")
    public Result<List<Map<String, Object>>> getReviewItems(
            @RequestParam @NotNull Long userId,
            @RequestParam(defaultValue = "60") int threshold) {
        List<PronunciationAttempt> weakAttempts = attemptMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<PronunciationAttempt>()
                .eq(PronunciationAttempt::getUserId, userId)
                .lt(PronunciationAttempt::getScore, threshold)
                .orderByAsc(PronunciationAttempt::getScore)
                .last("LIMIT 20")
        );
        List<Map<String, Object>> reviewItems = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (PronunciationAttempt a : weakAttempts) {
            // 尝试从多个来源推断方言类型
            String dialect = a.getMatchedVariant();
            if (dialect == null || dialect.isEmpty()) {
                if (a.getSentenceId() != null) {
                    DialectSentence s = sentenceMapper.selectById(a.getSentenceId());
                    if (s != null) dialect = s.getDialect();
                }
                if ((dialect == null || dialect.isEmpty()) && a.getLevelId() != null) {
                    DialectLessonLevel l = levelMapper.selectById(a.getLevelId());
                    if (l != null) dialect = l.getDialect();
                }
                if (dialect == null || dialect.isEmpty()) dialect = "henan";
            }
            // 去重：同一例句/关卡+方言只保留一条
            String key = (a.getSentenceId() != null ? "s" + a.getSentenceId() : "l" + a.getLevelId()) + "_" + dialect;
            if (seen.add(key)) {
                Map<String, Object> item = new java.util.LinkedHashMap<>();
                item.put("attemptId", a.getId());
                item.put("sentenceId", a.getSentenceId());
                item.put("levelId", a.getLevelId());
                item.put("dialect", dialect);
                item.put("score", a.getScore());
                item.put("mfccScore", a.getMfccScore());
                item.put("f0Score", a.getF0Score());
                item.put("feedback", a.getFeedback());
                item.put("lastAttemptTime", a.getCreateTime());
                item.put("reviewPriority", a.getScore() < 40 ? "high" : a.getScore() < 50 ? "medium" : "low");
                reviewItems.add(item);
            }
        }
        return Result.ok(reviewItems);
    }
}
