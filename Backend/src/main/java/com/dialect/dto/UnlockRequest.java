package com.dialect.dto;

import lombok.Data;
import javax.validation.constraints.NotNull;

@Data
public class UnlockRequest {
    @NotNull(message = "userId 不能为空")
    private Long userId;
    
    @NotNull(message = "cultureId 不能为空")
    private Long cultureId;
}
