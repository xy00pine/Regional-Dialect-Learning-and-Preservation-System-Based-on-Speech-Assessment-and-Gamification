package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * t_user 用户表
 * - coin：通用虚拟货币「方言币」
 */
@Data
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 微信 openid（演示阶段可用固定值 test_openid_001） */
    private String openId;
    
    private String phone;
    
    /** 用户编码（8-16位字母数字组合） */
    private String userCode;

    private String nickname;

    private String avatarUrl;

    /** 方言币余额 */
    private Integer coin;

    /** 总学习天数 */
    private Integer totalLearnDays;

    /** 已学习例句数 */
    private Integer totalSentences;

    /** 连续学习天数 */
    private Integer streakDays;

    /** 最后学习日期 */
    private LocalDate lastLearnDate;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
