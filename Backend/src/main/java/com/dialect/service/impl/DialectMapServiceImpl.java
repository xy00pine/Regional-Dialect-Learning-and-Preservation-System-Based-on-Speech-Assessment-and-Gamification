package com.dialect.service.impl;

import com.dialect.entity.DialectRegion;
import com.dialect.entity.DialectSentence;
import com.dialect.mapper.DialectRegionMapper;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.UserSentenceProgressMapper;
import com.dialect.service.DialectMapService;
import com.dialect.vo.RegionProgressVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
public class DialectMapServiceImpl implements DialectMapService {
    
    @Autowired
    private DialectRegionMapper regionMapper;
    
    @Autowired
    private DialectSentenceMapper sentenceMapper;
    
    @Autowired
    private UserSentenceProgressMapper progressMapper;
    
    private static final Map<String, String> DIALECT_MAP_FILES = new HashMap<>();
    
    static {
        DIALECT_MAP_FILES.put("henan", "henan");
        DIALECT_MAP_FILES.put("sichuan", "sichuan");
        DIALECT_MAP_FILES.put("yueyu", "guangdong");
        DIALECT_MAP_FILES.put("wuyu", "jiangsu");
    }
    
    private static final int LEARN_THRESHOLD = 3;
    
    @Override
    public List<RegionProgressVO> getRegionProgress(Long userId, String dialect) {
        List<DialectRegion> regions = regionMapper.findByDialect(dialect);
        List<RegionProgressVO> result = new ArrayList<>();

        if (regions.isEmpty()) {
            return result;
        }

        Map<String, Integer> variantLearnedCount = new HashMap<>();
        int totalSentences = 0;

        if (userId != null) {
            Long totalCount = sentenceMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<DialectSentence>()
                    .eq(DialectSentence::getDialect, dialect)
            );
            totalSentences = totalCount != null ? totalCount.intValue() : 0;

            for (DialectRegion region : regions) {
                String variant = region.getVariant();
                if (variant != null && !variant.isEmpty()) {
                    int count = progressMapper.countLearnedByUserAndDialectAndVariant(userId, dialect, variant);
                    variantLearnedCount.put(variant, count);
                }
            }

            log.info("User {} dialect {} total sentences: {}, variant learned counts: {}", userId, dialect, totalSentences, variantLearnedCount);
        }

        Map<String, RegionProgressVO> variantVoMap = new HashMap<>();

        for (DialectRegion region : regions) {
            RegionProgressVO vo = new RegionProgressVO();
            vo.setRegionCode(region.getRegionCode());
            vo.setRegionName(region.getRegionName());
            vo.setVariant(region.getVariant());
            vo.setVariantName(region.getVariantName());
            vo.setAdjacent(false);

            String variant = region.getVariant();
            int learnedCount = variantLearnedCount.getOrDefault(variant, 0);

            boolean isLearned = learnedCount >= LEARN_THRESHOLD;
            vo.setLearned(isLearned);

            if (isLearned) {
                vo.setProgress(100);
            } else if (totalSentences > 0) {
                int progress = (int) ((double) learnedCount / totalSentences * 100);
                vo.setProgress(Math.min(progress, 99));
            } else {
                vo.setProgress(0);
            }

            result.add(vo);
            if (variant != null) {
                variantVoMap.put(variant, vo);
            }
        }

        Map<String, Boolean> variantLearnedMap = new HashMap<>();
        for (DialectRegion region : regions) {
            String variant = region.getVariant();
            if (variant != null) {
                int learnedCount = variantLearnedCount.getOrDefault(variant, 0);
                variantLearnedMap.put(variant, learnedCount >= LEARN_THRESHOLD);
            }
        }

        for (DialectRegion region : regions) {
            String variant = region.getVariant();
            Boolean isLearned = variantLearnedMap.get(variant);
            if (isLearned != null && !isLearned && region.getAdjacentRegions() != null && !region.getAdjacentRegions().isEmpty()) {
                String[] adjacentCodes = region.getAdjacentRegions().split(",");
                for (String adjCode : adjacentCodes) {
                    String trimmedCode = adjCode.trim();
                    for (DialectRegion adjRegion : regions) {
                        if (adjRegion.getRegionCode().equals(trimmedCode)) {
                            Boolean adjLearned = variantLearnedMap.get(adjRegion.getVariant());
                            if (adjLearned != null && adjLearned) {
                                RegionProgressVO vo = variantVoMap.get(variant);
                                if (vo != null) {
                                    vo.setAdjacent(true);
                                }
                                break;
                            }
                        }
                    }
                }
            }
        }

        return result;
    }
    
    @Override
    public Map<String, Object> getMapData(String dialect) {
        Map<String, Object> result = new HashMap<>();
        String mapFile = DIALECT_MAP_FILES.get(dialect);
        if (mapFile != null) {
            result.put("mapFile", mapFile);
        }
        result.put("dialect", dialect);
        return result;
    }
}