package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> getOverview(@RequestParam Long userId) {
        Map<String, Object> overview = statsService.getLearningOverview(userId);
        return Result.ok(overview);
    }

    @GetMapping("/score-trend")
    public Result<List<Map<String, Object>>> getScoreTrend(
            @RequestParam Long userId,
            @RequestParam(defaultValue = "7") int days) {
        List<Map<String, Object>> trend = statsService.getScoreTrend(userId, days);
        return Result.ok(trend);
    }

    @GetMapping("/dialect-progress")
    public Result<List<Map<String, Object>>> getDialectProgress(@RequestParam Long userId) {
        List<Map<String, Object>> progress = statsService.getDialectProgress(userId);
        return Result.ok(progress);
    }

    @GetMapping("/calendar")
    public Result<List<Map<String, Object>>> getLearningCalendar(
            @RequestParam Long userId,
            @RequestParam String month) {
        List<Map<String, Object>> calendar = statsService.getLearningCalendar(userId, month);
        return Result.ok(calendar);
    }

    @GetMapping("/improvement")
    public Result<Map<String, Object>> getImprovementData(@RequestParam Long userId) {
        Map<String, Object> improvement = statsService.getImprovementData(userId);
        return Result.ok(improvement);
    }

    @GetMapping("/radar")
    public Result<Map<String, Object>> getRadarData(@RequestParam Long userId) {
        Map<String, Object> radar = statsService.getRadarData(userId);
        return Result.ok(radar);
    }

    @GetMapping("/weakness")
    public Result<Map<String, Object>> getWeaknessAnalysis(@RequestParam Long userId) {
        Map<String, Object> weakness = statsService.getWeaknessAnalysis(userId);
        return Result.ok(weakness);
    }
}
