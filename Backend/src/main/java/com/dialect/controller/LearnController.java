package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.LearnService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;
import java.util.Map;

// 模块一：方言轻学堂 - 关卡列表 + 发音练习提交
@Validated
@RestController
@RequestMapping("/learn")
@RequiredArgsConstructor
public class LearnController {

    private final LearnService learnService;

    // 关卡列表（早期接口，前端现在主要用 /level/list）
    @GetMapping("/levels")
    public Result<List<Map<String, Object>>> levels(@RequestParam(required = false) Long userId) {
        return Result.ok(learnService.listLevels(userId));
    }

    // 提交发音练习：上传录音 -> 评分 -> 发币 -> 更新进度
    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "levelId 不能为空") Long levelId,
            @RequestParam(required = false) MultipartFile audio
    ) throws IOException {
        return Result.ok(learnService.submitAttempt(userId, levelId, audio));
    }
}
