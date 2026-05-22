package com.dialect.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dialect.entity.DialectSentence;
import com.dialect.entity.User;
import com.dialect.entity.UserSentenceProgress;
import com.dialect.entity.AudioTemplate;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.mapper.DialectSentenceMapper;
import com.dialect.mapper.DialectVideoMapper;
import com.dialect.mapper.UserMapper;
import com.dialect.mapper.UserSentenceProgressMapper;
import com.dialect.service.CosAudioService;
import com.dialect.service.DailyTaskService;
import com.dialect.service.SentenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SentenceServiceImpl implements SentenceService {

    private final DialectSentenceMapper sentenceMapper;
    private final UserSentenceProgressMapper progressMapper;
    private final UserMapper userMapper;
    private final AudioTemplateMapper audioTemplateMapper;
    private final DialectVideoMapper dialectVideoMapper;
    private final DailyTaskService dailyTaskService;
    private final CosAudioService cosAudioService;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;
    
    @Value("${dialect.resource.material-path:d:/graduate/毕设方言素材}")
    private String materialPath;
    
    private static final String COS_BASE_URL = "https://sucai-1300044020.cos.ap-beijing.myqcloud.com/毕设方言素材/";
    
    private static final Map<String, String> VARIANT_VIDEO_PATH_MAP = new HashMap<>();
    private static final Map<String, String> DIALECT_VIDEO_PATH_MAP = new HashMap<>();
    static {
        VARIANT_VIDEO_PATH_MAP.put("henan_luoyang", "河南话/河南洛阳老城区/河南洛阳老城区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_kaifeng", "河南话/河南开封鼓楼区/河南开封鼓楼区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_zhengzhou", "河南话/河南郑州金水区/河南郑州金水区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_shangqiu", "河南话/河南商丘梁园区/河南商丘梁园区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("henan_lingbao", "河南话/河南三门峡灵宝/河南话三门峡灵宝例句学习");
        
        VARIANT_VIDEO_PATH_MAP.put("sichuan_chengdu", "四川话/四川话成都新都区/四川话成都新都区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_leshan", "四川话/四川乐山市市中区/四川乐山市市中区例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_yibin", "四川话/四川宜宾翠屏/四川宜宾翠屏例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_zigong", "四川话/四川自贡自流井/四川自贡自流井例句学习");
        VARIANT_VIDEO_PATH_MAP.put("sichuan_yaan", "四川话/四川话雅安雨城/四川话雅安雨城例句学习");
        
        DIALECT_VIDEO_PATH_MAP.put("henan", "河南话/河南商丘梁园区/河南商丘梁园区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("sichuan", "四川话/四川话成都新都区/四川话成都新都区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("wuyu", "吴语/吴语上海浦西中心城区/吴语上海浦西中心城区例句学习");
        DIALECT_VIDEO_PATH_MAP.put("yueyu", "粤语/粤语广东荔湾区/粤语广东荔湾区例句学习");
    }
    
    private String generateCosVideoUrl(String sentenceTitle, String dialect, String variant) {
        if (sentenceTitle == null || dialect == null) return null;
        
        String folderPath = null;
        if (variant != null && !variant.isEmpty()) {
            folderPath = VARIANT_VIDEO_PATH_MAP.get(variant);
        }
        if (folderPath == null) {
            folderPath = DIALECT_VIDEO_PATH_MAP.get(dialect);
        }
        if (folderPath == null) {
            folderPath = DIALECT_VIDEO_PATH_MAP.get("henan");
        }
        
        return COS_BASE_URL + folderPath + "/" + sentenceTitle + ".mp4";
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listSentences(Long userId, String dialect, String variant, Integer difficulty) {
        String cacheKey = "sentences:" + dialect + ":" + (variant != null ? variant : "all") + ":" + (difficulty != null ? difficulty : "all");
        List<Map<String, Object>> cachedBase = null;
        try {
            if (redisTemplate != null) {
                Object cached = redisTemplate.opsForValue().get(cacheKey);
                if (cached != null) {
                    cachedBase = (List<Map<String, Object>>) cached;
                }
            }
        } catch (Exception e) {
            log.warn("Redis缓存读取失败: {}", e.getMessage());
        }

        if (cachedBase != null) {
            return mergeUserProgress(cachedBase, userId, dialect, variant);
        }

        List<DialectSentence> sentences;
        List<AudioTemplate> variantTemplates = null;
        
        final boolean useVariant = variant != null && !variant.isEmpty() && variant.startsWith(dialect + "_");
        final String finalVariant = variant;
        
        if (useVariant) {
            variantTemplates = audioTemplateMapper.findByVariant(null, variant);
            Set<Long> sentenceIds = variantTemplates.stream()
                    .map(AudioTemplate::getSentenceId)
                    .collect(Collectors.toSet());
            
            if (sentenceIds.isEmpty()) {
                return new ArrayList<>();
            }
            
            sentences = sentenceMapper.selectList(
                    new LambdaQueryWrapper<DialectSentence>()
                            .in(DialectSentence::getId, sentenceIds)
                            .eq(difficulty != null, DialectSentence::getDifficulty, difficulty)
                            .orderByAsc(DialectSentence::getSortOrder)
            );
        } else {
            sentences = sentenceMapper.selectList(
                    new LambdaQueryWrapper<DialectSentence>()
                            .eq(DialectSentence::getDialect, dialect)
                            .eq(difficulty != null, DialectSentence::getDifficulty, difficulty)
                            .orderByAsc(DialectSentence::getSortOrder)
            );
        }

        Map<Long, String> ipaMap = new HashMap<>();
        Map<Long, String> audioMap = new HashMap<>();
        if (useVariant && variantTemplates != null) {
            for (AudioTemplate t : variantTemplates) {
                if (t.getIpaText() != null) {
                    ipaMap.put(t.getSentenceId(), t.getIpaText());
                }
                if (t.getAudioPath() != null) {
                    audioMap.put(t.getSentenceId(), t.getAudioPath());
                }
            }
        } else if (finalVariant != null && !finalVariant.isEmpty()) {
            List<AudioTemplate> templatesForIpa = audioTemplateMapper.findByVariant(null, finalVariant);
            for (AudioTemplate t : templatesForIpa) {
                if (t.getIpaText() != null) {
                    ipaMap.put(t.getSentenceId(), t.getIpaText());
                }
                if (t.getAudioPath() != null) {
                    audioMap.put(t.getSentenceId(), t.getAudioPath());
                }
            }
        }

        List<Map<String, Object>> sentencesResult = sentences.stream().map(sentence -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", sentence.getId());
            map.put("sentenceTitle", sentence.getSentenceTitle());
            map.put("difficulty", sentence.getDifficulty() != null ? sentence.getDifficulty() : 1);
            
            String videoUrl = null;
            if (finalVariant != null && !finalVariant.isEmpty()) {
                videoUrl = dialectVideoMapper.findVideoUrl(sentence.getId(), dialect, finalVariant);
            }
            if (videoUrl == null) {
                videoUrl = dialectVideoMapper.findVideoUrlByDialect(sentence.getId(), dialect);
            }
            if (videoUrl == null || videoUrl.isEmpty()) {
                videoUrl = generateCosVideoUrl(sentence.getSentenceTitle(), dialect, finalVariant);
            }
            map.put("videoUrl", videoUrl);
            map.put("learned", 0);
            map.put("evaluationScore", 0);
            if (ipaMap.containsKey(sentence.getId())) {
                map.put("ipaText", ipaMap.get(sentence.getId()));
            }
            if (audioMap.containsKey(sentence.getId())) {
                String rawAudioPath = audioMap.get(sentence.getId());
                String cosKey = convertToCosKey(rawAudioPath);
                if (cosKey != null) {
                    map.put("audioPath", cosAudioService.getTestAudioUrl(cosKey));
                } else {
                    map.put("audioPath", rawAudioPath);
                }
            }
            return map;
        }).collect(Collectors.toList());

        try {
            List<Map<String, Object>> cacheCopy = new ArrayList<>();
            for (Map<String, Object> item : sentencesResult) {
                cacheCopy.add(new LinkedHashMap<>(item));
            }
            if (redisTemplate != null) {
                redisTemplate.opsForValue().set(cacheKey, cacheCopy, 30, java.util.concurrent.TimeUnit.MINUTES);
            }
        } catch (Exception e) {
            log.warn("Redis缓存写入失败: {}", e.getMessage());
        }

        return mergeUserProgress(sentencesResult, userId, dialect, variant);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mergeUserProgress(List<Map<String, Object>> baseList, Long userId, String dialect, String variant) {
        if (userId == null) return baseList;

        boolean useVariant = variant != null && !variant.isEmpty() && variant.startsWith(dialect + "_");
        LambdaQueryWrapper<UserSentenceProgress> queryWrapper = new LambdaQueryWrapper<UserSentenceProgress>()
                .eq(UserSentenceProgress::getUserId, userId)
                .eq(UserSentenceProgress::getDialect, dialect);
        if (useVariant && variant != null) {
            queryWrapper.eq(UserSentenceProgress::getVariant, variant);
        }
        List<UserSentenceProgress> progressList = progressMapper.selectList(queryWrapper);

        Map<Long, Integer> learnedMap = new HashMap<>();
        Map<Long, Integer> scoreMap = new HashMap<>();
        for (UserSentenceProgress progress : progressList) {
            learnedMap.put(progress.getSentenceId(), progress.getLearned());
            if (progress.getEvaluationScore() != null) {
                scoreMap.put(progress.getSentenceId(), progress.getEvaluationScore());
            }
        }

        for (Map<String, Object> item : baseList) {
            Long id = ((Number) item.get("id")).longValue();
            item.put("learned", learnedMap.getOrDefault(id, 0));
            item.put("evaluationScore", scoreMap.getOrDefault(id, 0));
        }

        return baseList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> markAsLearned(Long userId, Long sentenceId, String dialect, String variant) {
        LambdaQueryWrapper<UserSentenceProgress> queryWrapper = new LambdaQueryWrapper<UserSentenceProgress>()
                .eq(UserSentenceProgress::getUserId, userId)
                .eq(UserSentenceProgress::getDialect, dialect)
                .eq(UserSentenceProgress::getSentenceId, sentenceId);
        if (variant != null && !variant.isEmpty()) {
            queryWrapper.eq(UserSentenceProgress::getVariant, variant);
        }
        UserSentenceProgress progress = progressMapper.selectOne(queryWrapper);

        if (progress == null || progress.getEvaluationScore() == null || progress.getEvaluationScore() < 60) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("message", "请先完成语音评测并达到60分以上");
            result.put("coinEarned", 0);
            result.put("currentCoin", 0);
            return result;
        }

        boolean isFirstTime = false;
        if (progress.getLearned() == 0) {
            progress.setLearned(1);
            progress.setLearnedAt(LocalDateTime.now());
            progressMapper.updateById(progress);
            isFirstTime = true;
        }

        if (isFirstTime) {
            userMapper.addCoin(userId, 1);
            dailyTaskService.progressTask(userId, "learn_sentences", 1);
        }

        User user = userMapper.selectById(userId);
        int currentCoin = (user != null && user.getCoin() != null) ? user.getCoin() : 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("message", "已标记为已学习");
        result.put("coinEarned", isFirstTime ? 1 : 0);
        result.put("currentCoin", currentCoin);
        return result;
    }

    @Override
    public Map<String, Object> getProgress(Long userId, String dialect, String variant) {
        List<DialectSentence> sentences;
        
        boolean useVariant = false;
        if (variant != null && !variant.isEmpty()) {
            if (variant.startsWith(dialect + "_")) {
                useVariant = true;
            }
        }
        
        if (useVariant) {
            List<AudioTemplate> templates = audioTemplateMapper.findByVariant(null, variant);
            Set<Long> sentenceIds = templates.stream()
                    .map(AudioTemplate::getSentenceId)
                    .collect(Collectors.toSet());
            
            if (sentenceIds.isEmpty()) {
                Map<String, Object> progress = new LinkedHashMap<>();
                progress.put("total", 0);
                progress.put("learned", 0);
                progress.put("percentage", 0);
                return progress;
            }
            
            sentences = sentenceMapper.selectList(
                    new LambdaQueryWrapper<DialectSentence>()
                            .in(DialectSentence::getId, sentenceIds)
            );
        } else {
            sentences = sentenceMapper.selectList(
                    new LambdaQueryWrapper<DialectSentence>()
                            .eq(DialectSentence::getDialect, dialect)
            );
        }
        
        int total = sentences.size();
        List<Long> sentenceIds = sentences.stream().map(DialectSentence::getId).collect(Collectors.toList());

        int learned = 0;
        if (userId != null && !sentenceIds.isEmpty()) {
            learned = progressMapper.selectCount(
                    new LambdaQueryWrapper<UserSentenceProgress>()
                            .eq(UserSentenceProgress::getUserId, userId)
                            .in(UserSentenceProgress::getSentenceId, sentenceIds)
                            .eq(UserSentenceProgress::getLearned, 1)
            ).intValue();
        }

        int percentage = total > 0 ? (int) ((double) learned / total * 100) : 0;

        Map<String, Object> progress = new LinkedHashMap<>();
        progress.put("total", total);
        progress.put("learned", learned);
        progress.put("percentage", percentage);
        return progress;
    }

    private String convertToCosKey(String audioPath) {
        if (audioPath == null) return null;
        for (String prefix : new String[]{
            "/home/miaocongxin/TestAudio/",
            "/home/miaocongxin/tester_audio/",
            "TestAudio/"
        }) {
            if (audioPath.startsWith(prefix)) {
                return audioPath.substring(prefix.length());
            }
        }
        if (!audioPath.startsWith("/") && !audioPath.contains(":")) {
            return audioPath;
        }
        return null;
    }
}
