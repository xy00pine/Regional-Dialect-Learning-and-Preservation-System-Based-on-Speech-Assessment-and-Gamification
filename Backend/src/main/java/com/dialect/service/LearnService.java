package com.dialect.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 模块一：方言轻学堂 Service 接口
 * 功能闭环：关卡列表 -> 提交练习 -> 评分 -> 发放方言币 -> 更新进度
 */
public interface LearnService {

    /**
     * 查询关卡列表（可选携带用户进度：bestScore/passed）
     *
     * @param userId 用户ID，可为空
     */
    List<Map<String, Object>> listLevels(Long userId);

    /**
     * 提交一次发音练习（保存录音、评分、发币、更新进度）
     *
     * @param userId  用户ID
     * @param levelId 关卡ID
     * @param audio   录音文件（可为空；演示时一般传）
     */
    Map<String, Object> submitAttempt(Long userId, Long levelId, MultipartFile audio) throws IOException;
}
