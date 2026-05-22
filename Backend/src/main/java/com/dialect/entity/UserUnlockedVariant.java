package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user_unlocked_variant")
public class UserUnlockedVariant {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long userId;
    
    private String variant;
    
    private String variantName;
    
    private Integer bestScore;
    
    private Integer unlockCount;
    
    private LocalDateTime firstUnlockAt;
    
    private LocalDateTime lastUnlockAt;
}
