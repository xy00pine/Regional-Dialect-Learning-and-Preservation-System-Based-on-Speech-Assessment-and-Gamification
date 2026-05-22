package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_quiz_record 用户答题记录表
 * 模块三：方言趣味练习
 */
@Data
@TableName("t_quiz_record")
public class QuizRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("quiz_id")
    private Long quizId;

    @TableField("quiz_type")
    private String quizType;

    @TableField("selected_option")
    private String selectedOption;

    private Integer score;

    @TableField("duration_ms")
    private Integer durationMs;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
