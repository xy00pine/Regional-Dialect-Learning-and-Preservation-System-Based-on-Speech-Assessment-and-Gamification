package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_user_level_progress 用户关卡进度表
 * - bestScore：该关卡历史最高分
 * - passed：是否通过（0/1）
 */
@Data
@TableName("t_user_level_progress")
public class UserLevelProgress {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long levelId;

    private Integer bestScore;

    /** 0=未通过 1=通过 */
    private Integer passed;

    /** 解锁时间（当前阶段用于记录首次产生进度的时间） */
    private LocalDateTime unlockTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
