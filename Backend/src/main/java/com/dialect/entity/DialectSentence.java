package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_dialect_sentence")
public class DialectSentence {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String dialect;
    private String sentenceTitle;
    private Integer difficulty;
    private Integer sortOrder;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
