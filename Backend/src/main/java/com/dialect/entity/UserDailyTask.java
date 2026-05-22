package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_user_daily_task")
public class UserDailyTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long taskId;

    private LocalDate taskDate;

    private Integer currentValue;

    private Integer isCompleted;

    private Integer isRewarded;

    private LocalDateTime completedAt;

    private LocalDateTime createTime;
}
