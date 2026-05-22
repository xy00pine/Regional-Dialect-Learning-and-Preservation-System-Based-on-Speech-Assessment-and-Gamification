package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_daily_task")
public class DailyTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String taskCode;

    private String taskName;

    private String taskDesc;

    private Integer targetValue;

    private Integer coinReward;

    private String icon;

    private Integer sortOrder;

    private Integer isActive;
}
