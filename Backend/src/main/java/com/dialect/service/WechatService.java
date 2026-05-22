package com.dialect.service;

import com.dialect.entity.User;

public interface WechatService {
    
    String getOpenId(String code);
    
    User loginByCode(String code);

    String getPhoneNumber(String code);
}