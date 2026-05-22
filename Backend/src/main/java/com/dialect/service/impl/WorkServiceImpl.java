package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.Template;
import com.dialect.entity.User;
import com.dialect.entity.Work;
import com.dialect.mapper.TemplateMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.mapper.WorkMapper;
import com.dialect.service.WorkService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 模块二：方言小剧场 Service 实现
 */
@Service
@RequiredArgsConstructor
public class WorkServiceImpl implements WorkService {

    private final TemplateMapper templateMapper;
    private final WorkMapper workMapper;
    private final UserMapper userMapper;

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    private static final String WORK_AUDIO_DIR = "work";

    @Override
    public List<Map<String, Object>> listTemplates() {
        List<Template> list = templateMapper.selectList(null);
        return list.stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("title", t.getTitle());
            m.put("scriptText", t.getScriptText());
            m.put("bgmPath", t.getBgmPath());
            m.put("stickerConfig", t.getStickerConfig());
            m.put("createdAt", t.getCreatedAt());
            m.put("difficulty", t.getDifficulty() != null ? t.getDifficulty() : 1);
            m.put("dubbing_count", workMapper.selectCount(
                    new LambdaQueryWrapper<Work>().eq(Work::getTemplateId, t.getId())));
            m.put("cover_image_url", t.getCoverImageUrl());
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitWork(Long userId, Long templateId, MultipartFile audio) throws IOException {
        Map<String, Object> res = new LinkedHashMap<>();

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        Template tpl = templateMapper.selectById(templateId);
        if (tpl == null) {
            throw new IllegalArgumentException("模板不存在");
        }

        String relativePath = null;
        if (audio == null || audio.isEmpty()) {
            throw new IllegalArgumentException("请先录制并上传作品音频");
        }
        relativePath = saveWorkAudio(userId, templateId, audio);

        Work w = new Work();
        w.setUserId(userId);
        w.setTemplateId(templateId);
        w.setAudioPath(relativePath);
        w.setLikesCount(0);
        workMapper.insert(w);

        userMapper.addCoin(userId, 1);

        res.put("workId", w.getId());
        res.put("coinEarned", 1);
        res.put("currentCoin", userMapper.selectById(userId).getCoin());
        return res;
    }

    @Override
    public List<Map<String, Object>> listWorks(Long userId) {
        if (userId == null) return Collections.emptyList();
        List<Work> list = workMapper.selectList(
                new LambdaQueryWrapper<Work>()
                        .eq(Work::getUserId, userId)
                        .orderByDesc(Work::getCreatedAt)
        );
        return list.stream().map(w -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", w.getId());
            m.put("userId", w.getUserId());
            m.put("templateId", w.getTemplateId());
            m.put("audioPath", w.getAudioPath());
            m.put("likesCount", w.getLikesCount());
            m.put("createdAt", w.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
    }

    private String saveWorkAudio(Long userId, Long templateId, MultipartFile file) throws IOException {
        Path base = Paths.get(uploadBaseDir, WORK_AUDIO_DIR);
        Files.createDirectories(base);

        String ext = "bin";
        String fn = file.getOriginalFilename();
        if (fn != null && fn.contains(".")) ext = fn.substring(fn.lastIndexOf('.') + 1);

        String name = userId + "_" + templateId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path target = base.resolve(name);
        Files.copy(file.getInputStream(), target);
        return WORK_AUDIO_DIR + "/" + name;
    }
}
