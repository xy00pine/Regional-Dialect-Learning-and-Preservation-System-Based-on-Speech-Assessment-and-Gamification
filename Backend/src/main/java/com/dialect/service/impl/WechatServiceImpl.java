package com.dialect.service.impl;

import com.dialect.entity.User;
import com.dialect.mapper.UserMapper;
import com.dialect.service.WechatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;

@Slf4j
@Service
public class WechatServiceImpl implements WechatService {
    
    @Value("${wechat.miniapp.appid:}")
    private String appId;
    
    @Value("${wechat.miniapp.secret:}")
    private String secret;
    
    private final UserMapper userMapper;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    public WechatServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    public String getOpenId(String code) {
        if (appId == null || appId.isEmpty() || appId.equals("your_appid_here")) {
            log.warn("WeChat appid not configured, using code as openId for development");
            return "dev_openid_" + code;
        }
        
        String url = String.format(
            "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
            appId, secret, code
        );
        
        try {
            String response = restTemplate.getForObject(url, String.class);
            log.info("WeChat login response: {}", response);
            
            JsonNode node = objectMapper.readTree(response);
            if (node.has("openid")) {
                return node.get("openid").asText();
            } else if (node.has("errcode")) {
                log.error("WeChat login error: {} - {}", node.get("errcode"), node.get("errmsg"));
                return null;
            }
        } catch (Exception e) {
            log.error("Failed to get openId from WeChat", e);
        }
        
        return null;
    }
    
    @Override
    public User loginByCode(String code) {
        String openId = getOpenId(code);
        
        if (openId == null) {
            return null;
        }
        
        User user = userMapper.selectByOpenId(openId);
        
        if (user == null) {
            user = new User();
            user.setOpenId(openId);
            user.setNickname("user_" + openId.substring(0, 8));
            user.setCoin(0);
            user.setCreateTime(LocalDateTime.now());
            user.setUpdateTime(LocalDateTime.now());
            userMapper.insert(user);
            log.info("Created new user with openId: {}", openId);
        } else {
            user.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(user);
            log.info("User logged in with openId: {}", openId);
        }
        
        return user;
    }

    @Override
    public String getPhoneNumber(String code) {
        if (appId == null || appId.isEmpty() || appId.equals("your_appid_here")) {
            log.warn("WeChat appid not configured, returning mock phone for development");
            return "138" + String.format("%08d", Math.abs(code.hashCode() % 100000000));
        }

        try {
            String accessTokenUrl = String.format(
                "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                appId, secret
            );
            String tokenResponse = restTemplate.getForObject(accessTokenUrl, String.class);
            JsonNode tokenNode = objectMapper.readTree(tokenResponse);
            if (!tokenNode.has("access_token")) {
                log.error("Failed to get access_token: {}", tokenResponse);
                return null;
            }
            String accessToken = tokenNode.get("access_token").asText();

            String phoneUrl = "https://api.weixin.qq.com/wxa/business/getuserphonenumber?access_token=" + accessToken;
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
            String body = "{\"code\":\"" + code + "\"}";
            org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(body, headers);
            String phoneResponse = restTemplate.postForObject(phoneUrl, entity, String.class);
            log.info("WeChat getPhoneNumber response: {}", phoneResponse);

            JsonNode phoneNode = objectMapper.readTree(phoneResponse);
            if (phoneNode.has("errcode") && phoneNode.get("errcode").asInt() == 0) {
                JsonNode phoneInfo = phoneNode.get("phone_info");
                if (phoneInfo != null && phoneInfo.has("phoneNumber")) {
                    return phoneInfo.get("phoneNumber").asText();
                }
            }
            log.error("WeChat getPhoneNumber error: {}", phoneResponse);
        } catch (Exception e) {
            log.error("Failed to get phone number from WeChat", e);
        }
        return null;
    }
}