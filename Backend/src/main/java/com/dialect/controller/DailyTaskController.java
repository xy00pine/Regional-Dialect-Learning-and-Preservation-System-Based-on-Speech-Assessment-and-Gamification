package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.DailyTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/daily-task")
@RequiredArgsConstructor
public class DailyTaskController {

    private final DailyTaskService dailyTaskService;

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(@RequestParam Long userId) {
        return Result.ok(dailyTaskService.getTodayTasks(userId));
    }

    @PostMapping("/claim")
    public Result<Map<String, Object>> claim(@RequestBody Map<String, Object> params) {
        if (params.get("userId") == null) {
            return Result.fail("userId 不能为空");
        }
        if (params.get("taskId") == null) {
            return Result.fail("taskId 不能为空");
        }
        Long userId = Long.valueOf(params.get("userId").toString());
        Long taskId = Long.valueOf(params.get("taskId").toString());

        boolean success = dailyTaskService.claimReward(userId, taskId);
        if (success) {
            return Result.ok(Map.of("claimed", true));
        }
        return Result.fail("领取失败，任务未完成或已领取");
    }
}
