package com.dialect.service;

import com.dialect.entity.User;

import java.util.List;
import java.util.Map;

/** 用户业务接口 */
public interface UserService {

    User getOrCreateByOpenId(String openId);

    User getById(Long userId);

    void updateById(User user);

    void addCoin(Long userId, int delta);

    /** 个人中心资料：头像、昵称、ID、等级、打卡天数、方言币、徽章数 */
    Map<String, Object> getProfile(Long userId);

    /** 用户已解锁徽章列表（id、name、icon） */
    List<Map<String, Object>> getBadges(Long userId);

    /** 未读消息数，无消息系统则返回 0 */
    int getUnreadCount(Long userId);
    
    /** 检查昵称是否已存在 */
    boolean checkNicknameExists(String nickname);
}
