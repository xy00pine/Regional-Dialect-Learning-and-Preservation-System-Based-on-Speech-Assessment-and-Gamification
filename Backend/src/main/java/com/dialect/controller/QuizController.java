package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.QuizService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

// 答题模块 - 选择题/听音辨义/随机出题/答题统计
@Validated
@RestController
@RequestMapping("/quiz")
@RequiredArgsConstructor
public class QuizController {

    private final QuizService quizService;

    // 按类型/难度查题目列表
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer difficulty
    ) {
        return Result.ok(quizService.listQuiz(type, difficulty));
    }

    // 提交选择题答案
    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "quizId 不能为空") Long quizId,
            @RequestParam @NotNull(message = "selectedOption 不能为空") String selectedOption,
            @RequestParam(required = false) Integer durationMs
    ) {
        return Result.ok(quizService.submitAnswer(userId, quizId, selectedOption, durationMs));
    }

    // 答题记录
    @GetMapping("/record")
    public Result<List<Map<String, Object>>> record(@RequestParam(required = false) Long userId) {
        return Result.ok(quizService.listRecord(userId));
    }

    // 答题统计（正确率、连续答对等）
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestParam(required = false) Long userId) {
        return Result.ok(quizService.getStats(userId));
    }

    // 各类型最佳分数
    @GetMapping("/best-scores")
    public Result<Map<String, Integer>> bestScores(@RequestParam(required = false) Long userId) {
        return Result.ok(quizService.getBestScores(userId));
    }

    // 随机拉一道题（每日一测用）
    @GetMapping("/random")
    public Result<Map<String, Object>> random(
            @RequestParam(required = false) String type
    ) {
        return Result.ok(quizService.getRandomQuiz(type));
    }

    // 听音辨义：根据方言拉题目
    @GetMapping("/listen-meaning")
    public Result<Map<String, Object>> listenMeaning(
            @RequestParam(required = false) String dialect
    ) {
        return Result.ok(quizService.getListenMeaningQuiz(dialect));
    }

    // 听音辨义：提交答案
    @PostMapping("/listen-meaning/submit")
    public Result<Map<String, Object>> submitListenMeaning(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "sentenceId 不能为空") Long sentenceId,
            @RequestParam @NotNull(message = "selectedText 不能为空") String selectedText,
            @RequestParam(required = false) Integer durationMs
    ) {
        return Result.ok(quizService.submitListenMeaningAnswer(userId, sentenceId, selectedText, durationMs));
    }
}
