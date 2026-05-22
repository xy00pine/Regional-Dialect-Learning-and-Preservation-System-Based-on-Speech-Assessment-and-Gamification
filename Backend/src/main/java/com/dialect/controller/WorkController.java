package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.WorkService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 模块二：方言小剧场 Controller
 * - 查询模板列表
 * - 提交作品（音频 + 模板ID）
 * - 查询用户作品列表
 */
@Validated
@RestController
@RequestMapping("/work")
@RequiredArgsConstructor
public class WorkController {

    private final WorkService workService;

    /**
     * 查询模板列表
     * GET /api/work/templates
     */
    @GetMapping("/templates")
    public Result<List<Map<String, Object>>> templates() {
        return Result.ok(workService.listTemplates());
    }

    /**
     * 提交作品（multipart/form-data）
     * POST /api/work/submit
     * form-data: userId, templateId, audio(File)
     * 成功发放 1 方言币
     */
    @PostMapping("/submit")
    public Result<Map<String, Object>> submit(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "templateId 不能为空") Long templateId,
            @RequestParam(required = false) MultipartFile audio
    ) throws IOException {
        return Result.ok(workService.submitWork(userId, templateId, audio));
    }

    /**
     * 查询用户作品列表
     * GET /api/work/list?userId=xxx
     */
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Long userId) {
        return Result.ok(workService.listWorks(userId));
    }
}
