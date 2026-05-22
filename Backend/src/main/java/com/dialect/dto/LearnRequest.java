package com.dialect.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class LearnRequest {
    @NotNull(message = "userId 不能为空")
    private Long userId;
    
    @NotNull(message = "sentenceId 不能为空")
    private Long sentenceId;
    
    @NotNull(message = "dialect 不能为空")
    private String dialect;
    
    private String variant;
}
