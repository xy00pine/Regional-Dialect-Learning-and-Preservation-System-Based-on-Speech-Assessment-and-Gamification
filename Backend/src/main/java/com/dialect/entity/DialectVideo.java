package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_dialect_video")
public class DialectVideo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sentenceId;

    private String dialect;

    private String variant;

    private String videoUrl;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
