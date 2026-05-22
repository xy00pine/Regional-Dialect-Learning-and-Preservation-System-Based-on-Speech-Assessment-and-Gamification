package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_dialect_lesson_level 学习关卡表
 */
@Data
@TableName("t_dialect_lesson_level")
public class DialectLessonLevel {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 方言标识 wusu/sichuan/henan/beijing */
    private String dialect;

    /** 关卡序号：1、2、3...（同方言内唯一） */
    private Integer levelNo;

    /** 关卡标题：如「你好」 */
    private String title;

    /** 方言文本/谐音提示 */
    private String dialectText;

    /** 标准发音音频路径（相对 uploads/，可为空） */
    private String standardAudioUrl;

    /** 解锁所需方言币（当前阶段不启用解锁校验） */
    private Integer unlockCoin;

    private Integer difficulty;

    private Integer sortOrder;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
