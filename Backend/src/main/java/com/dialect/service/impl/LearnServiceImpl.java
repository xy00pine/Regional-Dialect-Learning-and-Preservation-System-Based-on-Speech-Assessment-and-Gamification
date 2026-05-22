package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.DialectLessonLevel;
import com.dialect.entity.PronunciationAttempt;
import com.dialect.entity.User;
import com.dialect.entity.UserLevelProgress;
import com.dialect.mapper.DialectLessonLevelMapper;
import com.dialect.mapper.PronunciationAttemptMapper;
import com.dialect.mapper.UserLevelProgressMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.service.LearnService;
import com.dialect.util.PronunciationScoreUtil;
import com.dialect.util.PronunciationScoreUtil.ScoreResult;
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
 * 模块一：方言轻学堂 Service 实现
 */
@Service
@RequiredArgsConstructor
public class LearnServiceImpl implements LearnService {

    private final UserMapper userMapper;
    private final DialectLessonLevelMapper levelMapper;
    private final UserLevelProgressMapper progressMapper;
    private final PronunciationAttemptMapper attemptMapper;

    @Value("${dialect.upload.base-dir:./uploads}")
    private String uploadBaseDir;

    @Value("${dialect.upload.audio-dir:audio}")
    private String audioDir;

    @Override
    public List<Map<String, Object>> listLevels(Long userId) {
        List<DialectLessonLevel> levels = levelMapper.selectList(
                new LambdaQueryWrapper<DialectLessonLevel>()
                        .orderByDesc(DialectLessonLevel::getSortOrder)
                        .orderByAsc(DialectLessonLevel::getLevelNo)
        );

        Map<Long, UserLevelProgress> progressMap = Collections.emptyMap();
        if (userId != null) {
            List<UserLevelProgress> plist = progressMapper.selectList(
                    new LambdaQueryWrapper<UserLevelProgress>().eq(UserLevelProgress::getUserId, userId)
            );
            progressMap = plist.stream().collect(Collectors.toMap(UserLevelProgress::getLevelId, p -> p));
        }

        Map<Long, UserLevelProgress> finalProgressMap = progressMap;
        return levels.stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("levelNo", l.getLevelNo());
            m.put("title", l.getTitle());
            m.put("dialectText", l.getDialectText());
            m.put("standardAudioUrl", l.getStandardAudioUrl());
            m.put("unlockCoin", l.getUnlockCoin());
            m.put("unlocked", true);

            UserLevelProgress p = finalProgressMap.get(l.getId());
            if (p == null) {
                m.put("bestScore", null);
                m.put("passed", false);
            } else {
                m.put("bestScore", p.getBestScore());
                m.put("passed", p.getPassed() != null && p.getPassed() == 1);
            }
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitAttempt(Long userId, Long levelId, MultipartFile audio) throws IOException {
        User user = userMapper.selectById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");
        DialectLessonLevel level = levelMapper.selectById(levelId);
        if (level == null) throw new IllegalArgumentException("关卡不存在");

        String relativeAudioPath = null;
        if (audio != null && !audio.isEmpty()) {
            relativeAudioPath = saveAudio(userId, levelId, audio);
        }

        ScoreResult sr;
        if (relativeAudioPath == null) {
            sr = new ScoreResult(0, "请先录音", 0, false);
        } else {
            String userAbsPath = Paths.get(uploadBaseDir, relativeAudioPath).toAbsolutePath().toString();
            String standardAudioUrl = level.getStandardAudioUrl();
            if (standardAudioUrl != null && !standardAudioUrl.isEmpty()) {
                String standardAbsPath = Paths.get(uploadBaseDir, standardAudioUrl).toAbsolutePath().toString();
                java.io.File standardFile = new java.io.File(standardAbsPath);
                if (standardFile.exists()) {
                    sr = PronunciationScoreUtil.evaluateWithDTW(userAbsPath, standardAbsPath);
                } else {
                    sr = new ScoreResult(0, "标准音频不存在，无法评测", 0, false);
                }
            } else {
                sr = new ScoreResult(0, "该关卡暂无标准音频", 0, false);
            }
        }

        PronunciationAttempt attempt = new PronunciationAttempt();
        attempt.setUserId(userId);
        attempt.setLevelId(levelId);
        attempt.setScore(sr.getScore());
        attempt.setFeedback(sr.getFeedback());
        attempt.setCoinEarned(sr.getCoinEarned());
        attempt.setAudioPath(relativeAudioPath);
        attempt.setMatchedVariant(level.getDialect());
        attemptMapper.insert(attempt);

        if (sr.getCoinEarned() > 0) {
            userMapper.addCoin(userId, sr.getCoinEarned());
        }

        upsertProgress(userId, levelId, sr.getScore(), sr.isPassed());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("score", sr.getScore());
        res.put("feedback", sr.getFeedback());
        res.put("coinEarned", sr.getCoinEarned());
        res.put("currentCoin", userMapper.selectById(userId).getCoin());
        res.put("passed", sr.isPassed());
        return res;
    }

    private String saveAudio(Long userId, Long levelId, MultipartFile file) throws IOException {
        Path base = Paths.get(uploadBaseDir, audioDir);
        Files.createDirectories(base);

        String ext = "bin";
        String fn = file.getOriginalFilename();
        if (fn != null && fn.contains(".")) {
            ext = fn.substring(fn.lastIndexOf('.') + 1);
        }

        String name = userId + "_" + levelId + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;

        Path target = base.resolve(name);
        Files.copy(file.getInputStream(), target);

        return audioDir + "/" + name;
    }

    private void upsertProgress(Long userId, Long levelId, int score, boolean passed) {
        UserLevelProgress p = progressMapper.selectOne(
                new LambdaQueryWrapper<UserLevelProgress>()
                        .eq(UserLevelProgress::getUserId, userId)
                        .eq(UserLevelProgress::getLevelId, levelId)
        );

        int passedVal = passed ? 1 : 0;

        if (p == null) {
            UserLevelProgress n = new UserLevelProgress();
            n.setUserId(userId);
            n.setLevelId(levelId);
            n.setBestScore(score);
            n.setPassed(passedVal);
            n.setUnlockTime(LocalDateTime.now());
            progressMapper.insert(n);
            return;
        }

        int oldBest = p.getBestScore() == null ? 0 : p.getBestScore();
        p.setBestScore(Math.max(oldBest, score));
        if (passed) {
            p.setPassed(1);
        }
        progressMapper.updateById(p);
    }
}
