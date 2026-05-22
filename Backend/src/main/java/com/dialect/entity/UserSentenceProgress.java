package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_sentence_progress")
public class UserSentenceProgress {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String dialect;
    private String variant;
    private Long sentenceId;
    private Integer learned;
    private Integer evaluationScore;
    private LocalDateTime learnedAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
