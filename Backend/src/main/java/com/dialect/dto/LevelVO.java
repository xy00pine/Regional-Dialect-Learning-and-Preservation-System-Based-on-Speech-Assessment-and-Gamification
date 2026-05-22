package com.dialect.dto;

import lombok.Data;

/**
 * 关卡列表项 VO，返回给前端
 */
@Data
public class LevelVO {

    private Long id;
    private Integer levelNo;
    private String title;
    private String dialectText;
    /** 标准发音地址，占位可空 */
    private String standardAudioUrl;
    private Integer unlockCoin;
    private Integer difficulty;
    /** 当前用户该关卡最佳分，未练习为 null */
    private Integer bestScore;
    /** 是否已通过 */
    private Boolean passed;
    /** 是否已解锁（当前阶段默认均解锁） */
    private Boolean unlocked;
}
