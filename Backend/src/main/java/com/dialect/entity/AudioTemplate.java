package com.dialect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_audio_template")
public class AudioTemplate {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long sentenceId;
    
    private String dialect;
    
    private String variant;

    private String variantName;

    private String templateType;
    
    private String usageType;
    
    private String speakerId;
    
    private String speakerName;
    
    private String speakerGender;
    
    private Integer speakerAge;
    
    private String speakerRegion;
    
    private String speakerDescription;
    
    private String audioPath;
    
    private String dialectText;

    private String ipaText;
    
    private String audioFilename;
    
    private BigDecimal audioDuration;
    
    private String audioFormat;
    
    private Integer sampleRate;
    
    private Integer qualityScore;
    
    private Integer isActive;
    
    private Integer isPrimary;

    private Integer isGenerated;
    
    private Integer priority;
    
    private String sourceInfo;
    
    private String remark;
    
    private String createdBy;
    
    private LocalDateTime createdAt;
    
    private LocalDateTime updatedAt;
}
