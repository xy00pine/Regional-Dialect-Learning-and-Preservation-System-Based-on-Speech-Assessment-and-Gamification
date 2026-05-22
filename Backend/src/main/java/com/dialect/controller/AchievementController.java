package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.AchievementService;
import com.dialect.vo.AchievementVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/achievement")
public class AchievementController {
    
    @Autowired
    private AchievementService achievementService;
    
    @GetMapping("/list")
    public Result<List<AchievementVO>> getUserAchievements(@RequestParam Long userId) {
        List<AchievementVO> achievements = achievementService.getUserAchievements(userId);
        return Result.ok(achievements);
    }
}
