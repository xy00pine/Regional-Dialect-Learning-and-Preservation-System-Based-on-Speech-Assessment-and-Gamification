package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.dto.LevelVO;
import com.dialect.entity.DialectLessonLevel;
import com.dialect.entity.UserLevelProgress;
import com.dialect.mapper.DialectLessonLevelMapper;
import com.dialect.mapper.UserLevelProgressMapper;
import com.dialect.service.LevelService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LevelServiceImpl implements LevelService {

    private final DialectLessonLevelMapper levelMapper;
    private final UserLevelProgressMapper progressMapper;

    @Value("${server.servlet.context-path:/api}")
    private String contextPath;

    @Override
    public List<LevelVO> listLevels(Long userId, String dialect, Integer difficulty) {
        String dialectFilter = (dialect != null && !dialect.trim().isEmpty()) ? dialect.trim() : "wusu";
        LambdaQueryWrapper<DialectLessonLevel> q = new LambdaQueryWrapper<>();
        q.eq(DialectLessonLevel::getDialect, dialectFilter);
        if (difficulty != null) {
            q.eq(DialectLessonLevel::getDifficulty, difficulty);
        }
        q.orderByDesc(DialectLessonLevel::getSortOrder).orderByAsc(DialectLessonLevel::getLevelNo);
        List<DialectLessonLevel> levels = levelMapper.selectList(q);

        Map<Long, UserLevelProgress> progressMap = Map.of();
        if (userId != null) {
            List<UserLevelProgress> list = progressMapper.selectList(
                    new LambdaQueryWrapper<UserLevelProgress>().eq(UserLevelProgress::getUserId, userId));
            progressMap = list.stream().collect(Collectors.toMap(UserLevelProgress::getLevelId, p -> p));
        }

        final Map<Long, UserLevelProgress> map = progressMap;
        return levels.stream().map(l -> {
            LevelVO vo = new LevelVO();
            vo.setId(l.getId());
            vo.setLevelNo(l.getLevelNo());
            vo.setTitle(l.getTitle());
            vo.setDialectText(l.getDialectText());
            vo.setStandardAudioUrl(toFullAudioUrl(l.getStandardAudioUrl()));
            vo.setUnlockCoin(l.getUnlockCoin());
            vo.setDifficulty(l.getDifficulty() != null ? l.getDifficulty() : 1);
            vo.setUnlocked(true);
            UserLevelProgress p = map.get(l.getId());
            if (p != null) {
                vo.setBestScore(p.getBestScore());
                vo.setPassed(p.getPassed() != null && p.getPassed() == 1);
            } else {
                vo.setBestScore(null);
                vo.setPassed(false);
            }
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public DialectLessonLevel getById(Long levelId) {
        return levelMapper.selectById(levelId);
    }

    private String toFullAudioUrl(String path) {
        if (path == null || path.isEmpty()) return null;
        return contextPath + "/upload/" + path;
    }
}
