package com.dialect.controller;

import com.dialect.common.Result;
import com.dialect.service.LeaderboardService;
import com.dialect.vo.LeaderboardVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/leaderboard")
public class LeaderboardController {
    
    @Autowired
    private LeaderboardService leaderboardService;
    
    @GetMapping("/weekly")
    public Result<List<LeaderboardVO>> getWeeklyLeaderboard(
            @RequestParam(required = false) Long userId) {
        List<LeaderboardVO> leaderboard = leaderboardService.getWeeklyLeaderboard(userId, null);
        return Result.ok(leaderboard);
    }
    
    @GetMapping("/total")
    public Result<List<LeaderboardVO>> getTotalLeaderboard(
            @RequestParam(required = false) Long userId) {
        List<LeaderboardVO> leaderboard = leaderboardService.getTotalLeaderboard(userId, null);
        return Result.ok(leaderboard);
    }

    @GetMapping("/quiz/weekly")
    public Result<List<LeaderboardVO>> getQuizWeeklyLeaderboard(
            @RequestParam(required = false) Long userId) {
        List<LeaderboardVO> leaderboard = leaderboardService.getQuizWeeklyLeaderboard(userId, null);
        return Result.ok(leaderboard);
    }

    @GetMapping("/quiz/total")
    public Result<List<LeaderboardVO>> getQuizTotalLeaderboard(
            @RequestParam(required = false) Long userId) {
        List<LeaderboardVO> leaderboard = leaderboardService.getQuizTotalLeaderboard(userId, null);
        return Result.ok(leaderboard);
    }
}
