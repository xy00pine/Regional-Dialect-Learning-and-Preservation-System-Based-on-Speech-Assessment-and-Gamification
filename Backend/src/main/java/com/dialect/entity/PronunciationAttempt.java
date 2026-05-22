package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_pronunciation_attempt")
public class PronunciationAttempt {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long levelId;

    private Long sentenceId;

    private String mode;

    private String matchedVariant;

    private Integer score;

    private Integer mfccScore;

    private Integer f0Score;

    private String feedback;

    private Integer coinEarned;

    private String audioPath;

    private LocalDateTime createTime;
}
