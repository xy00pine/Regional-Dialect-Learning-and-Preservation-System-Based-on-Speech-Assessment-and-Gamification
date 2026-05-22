package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.dto.LearnRequest;
import com.dialect.service.SentenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequestMapping("/sentence")
@RequiredArgsConstructor
public class SentenceController {

    private final SentenceService sentenceService;

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(
            @RequestParam(required = false) Long userId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect,
            @RequestParam(required = false) String variant,
            @RequestParam(required = false) Integer difficulty
    ) {
        return Result.ok(sentenceService.listSentences(userId, dialect, variant, difficulty));
    }

    @PostMapping("/learn")
    public Result<Map<String, Object>> learn(@Valid @RequestBody LearnRequest request) {
        return Result.ok(sentenceService.markAsLearned(request.getUserId(), request.getSentenceId(), request.getDialect(), request.getVariant()));
    }

    @GetMapping("/progress")
    public Result<Map<String, Object>> progress(
            @RequestParam(required = false) Long userId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect,
            @RequestParam(required = false) String variant
    ) {
        return Result.ok(sentenceService.getProgress(userId, dialect, variant));
    }
}
