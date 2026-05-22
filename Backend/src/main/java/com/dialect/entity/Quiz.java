package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_quiz 练习题目表
 * 模块三：方言趣味练习
 */
@Data
@TableName("t_quiz")
public class Quiz {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("level_type")
    private String levelType;

    @TableField("question_text")
    private String questionText;

    @TableField("option_a")
    private String optionA;

    @TableField("option_b")
    private String optionB;

    @TableField("option_c")
    private String optionC;

    @TableField("option_d")
    private String optionD;

    @TableField("correct_option")
    private String correctOption;

    private Integer difficulty;

    @TableField("video_url")
    private String videoUrl;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
