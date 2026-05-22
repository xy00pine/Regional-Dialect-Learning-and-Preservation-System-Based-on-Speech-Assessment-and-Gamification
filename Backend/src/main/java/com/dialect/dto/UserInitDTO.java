package com.dialect.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 用户初始化请求 DTO
 */
@Data
public class UserInitDTO {

    @NotBlank(message = "openId 不能为空")
    private String openId;
}
