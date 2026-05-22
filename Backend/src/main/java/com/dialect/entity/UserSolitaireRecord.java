package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_solitaire_record")
public class UserSolitaireRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long sentenceId;
    private String dialect;
    private String variant;
    private Integer bestScore;
    private Integer attemptCount;
    private LocalDateTime lastAttemptTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
