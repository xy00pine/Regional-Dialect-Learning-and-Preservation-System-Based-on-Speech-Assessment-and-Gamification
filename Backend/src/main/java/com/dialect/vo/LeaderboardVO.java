package com.dialect.vo;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class LeaderboardVO {
    private Integer rank;
    private Long userId;
    private String userCode;
    private String nickname;
    private String avatarUrl;
    private Integer totalScore;
    private Integer challengeCount;
    private Boolean isCurrentUser;
}
