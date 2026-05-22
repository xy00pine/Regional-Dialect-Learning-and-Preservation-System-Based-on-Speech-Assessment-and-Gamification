package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_dialect_culture")
public class DialectCulture {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String dialect;
    private String category;
    private String title;
    private String videoUrl;
    private String coverUrl;
    private Integer isFree;
    private Integer unlockOrder;
    private Integer sortOrder;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
