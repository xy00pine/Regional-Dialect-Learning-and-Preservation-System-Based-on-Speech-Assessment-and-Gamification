package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_achievement")
public class UserAchievement {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long userId;
    
    private Long achievementId;
    
    private Integer unlocked;
    
    private LocalDateTime unlockedAt;
    
    private Integer progress;
    
    private LocalDateTime createTime;
}
