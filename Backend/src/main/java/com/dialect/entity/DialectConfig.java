package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_dialect_config")
public class DialectConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String dialectCode;

    private String dialectName;

    private String description;

    private Integer sortOrder;

    private Integer isActive;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
