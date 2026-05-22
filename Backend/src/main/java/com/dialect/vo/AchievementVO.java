package com.dialect.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AchievementVO {
    private Long id;
    private String code;
    private String name;
    private String description;
    private String iconUrl;
    private Integer coinReward;
    private Boolean unlocked;
    private LocalDateTime unlockedAt;
    private Integer progress;
    private Integer targetProgress;
}
