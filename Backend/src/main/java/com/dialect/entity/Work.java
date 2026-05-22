package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_work 用户作品表
 * 模块二：方言小剧场
 */
@Data
@TableName("t_work")
public class Work {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("template_id")
    private Long templateId;

    /** 用户配音音频路径 */
    @TableField("audio_path")
    private String audioPath;

    /** 点赞数（预留） */
    @TableField("likes_count")
    private Integer likesCount;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
