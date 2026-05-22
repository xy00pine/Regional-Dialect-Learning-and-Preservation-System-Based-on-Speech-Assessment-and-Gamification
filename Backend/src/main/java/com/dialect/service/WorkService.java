package com.dialect.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 模块二：方言小剧场 Service 接口
 * 模板查询、作品上传、作品列表
 */
public interface WorkService {

    /** 查询模板列表 */
    List<Map<String, Object>> listTemplates();

    /**
     * 提交作品（音频 + 模板ID）
     * 成功则发放 1 方言币，返回 success/失败信息
     */
    Map<String, Object> submitWork(Long userId, Long templateId, MultipartFile audio) throws IOException;

    /** 查询用户作品列表 */
    List<Map<String, Object>> listWorks(Long userId);
}
