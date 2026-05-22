package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.DialectMapService;
import com.dialect.vo.RegionProgressVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

@Slf4j
@Validated
@RestController
@RequestMapping("/dialect-map")
public class DialectMapController {
    
    @Autowired
    private DialectMapService dialectMapService;
    
    @GetMapping("/progress")
    public Result<List<RegionProgressVO>> getRegionProgress(
            @RequestParam @NotNull(message = "userId 不能为空") Long userId,
            @RequestParam @NotNull(message = "dialect 不能为空") String dialect) {
        List<RegionProgressVO> progress = dialectMapService.getRegionProgress(userId, dialect);
        return Result.ok(progress);
    }
    
    @GetMapping("/data")
    public Result<Map<String, Object>> getMapData(@RequestParam String dialect) {
        Map<String, Object> data = dialectMapService.getMapData(dialect);
        return Result.ok(data);
    }
}
