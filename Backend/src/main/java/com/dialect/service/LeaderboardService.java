package com.dialect.service;

import com.dialect.vo.LeaderboardVO;
import java.util.List;

public interface LeaderboardService {
    List<LeaderboardVO> getWeeklyLeaderboard(Long currentUserId, String dialect);
    List<LeaderboardVO> getTotalLeaderboard(Long currentUserId, String dialect);
    List<LeaderboardVO> getQuizWeeklyLeaderboard(Long currentUserId, String dialect);
    List<LeaderboardVO> getQuizTotalLeaderboard(Long currentUserId, String dialect);
}
