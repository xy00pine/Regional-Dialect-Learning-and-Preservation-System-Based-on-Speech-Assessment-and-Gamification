package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("t_dialect_region")
public class DialectRegion {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private String dialect;
    
    private String variant;
    
    private String variantName;
    
    private String regionCode;
    
    private String regionName;
    
    private String adjacentRegions;
    
    private Integer sortOrder;
}
