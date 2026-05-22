package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_culture_unlock")
public class UserCultureUnlock {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String dialect;
    private Long cultureId;
    private Integer unlocked;
    private LocalDateTime unlockedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
