package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.CheckInService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/checkin")
@RequiredArgsConstructor
public class CheckInController {

    private final CheckInService checkInService;

    @PostMapping("/do")
    public Result<Map<String, Object>> checkIn(@RequestBody Map<String, Object> params) {
        if (params.get("userId") == null) {
            return Result.fail("userId 不能为空");
        }
        Long userId = Long.valueOf(params.get("userId").toString());
        Map<String, Object> result = checkInService.checkIn(userId);
        if (Boolean.TRUE.equals(result.get("success"))) {
            return Result.ok(result);
        }
        return Result.fail(result.get("message") != null ? result.get("message").toString() : "签到失败");
    }

    @GetMapping("/status")
    public Result<Map<String, Object>> status(@RequestParam Long userId) {
        return Result.ok(checkInService.getCheckInStatus(userId));
    }
}
