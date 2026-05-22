package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.dto.UnlockRequest;
import com.dialect.service.CultureService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequestMapping("/culture")
@RequiredArgsConstructor
public class CultureController {

    private final CultureService cultureService;

    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(
            @RequestParam(required = false) Long userId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect
    ) {
        return Result.ok(cultureService.listCultures(userId, dialect));
    }

    @GetMapping("/detail")
    public Result<Map<String, Object>> detail(@RequestParam @NotNull Long id) {
        return Result.ok(cultureService.getCultureDetail(id));
    }

    @PostMapping("/unlock")
    public Result<Map<String, Object>> unlock(@Valid @RequestBody UnlockRequest request) {
        return Result.ok(cultureService.unlockWithCoin(request.getUserId(), request.getCultureId()));
    }

    @GetMapping("/progress")
    public Result<Map<String, Object>> progress(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect
    ) {
        return Result.ok(cultureService.getProgress(userId, dialect));
    }
}
