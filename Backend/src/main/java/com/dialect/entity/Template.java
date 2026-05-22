package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * t_template 作品模板表
 * 模块二：方言小剧场
 */
@Data
@TableName("t_template")
public class Template {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 模板标题 */
    private String title;

    /** 难度 1简单 2中等 3困难，默认 1 */
    private Integer difficulty;

    /** 封面图 URL（可选） */
    @TableField("cover_image_url")
    private String coverImageUrl;

    /** 剧本/旁白文案 */
    @TableField("script_text")
    private String scriptText;

    /** 背景音乐路径 */
    @TableField("bgm_path")
    private String bgmPath;

    /** 贴纸/特效配置（扩展用） */
    @TableField("sticker_config")
    private String stickerConfig;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
