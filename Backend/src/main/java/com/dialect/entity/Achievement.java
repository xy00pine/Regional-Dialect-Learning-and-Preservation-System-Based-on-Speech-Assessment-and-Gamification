package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_achievement")
public class Achievement {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private String code;
    
    private String name;
    
    private String description;
    
    private String conditionType;
    
    private Integer conditionValue;
    
    private String iconUrl;
    
    private Integer coinReward;
    
    private Integer sortOrder;
    
    private LocalDateTime createTime;
}
