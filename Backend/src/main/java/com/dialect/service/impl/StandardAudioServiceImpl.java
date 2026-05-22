package com.dialect.service.impl;

import com.dialect.config.CosConfig;
import com.dialect.entity.AudioTemplate;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.service.CosAudioService;
import com.dialect.service.StandardAudioService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class StandardAudioServiceImpl implements StandardAudioService {

    @Value("${dialect.evaluation.standard-audio-mode:cos}")
    private String audioMode;

    @Value("${dialect.evaluation.local-audio-path:./standard_audio}")
    private String localAudioPath;

    @Autowired
    private CosAudioService cosAudioService;

    @Autowired
    private CosConfig cosConfig;

    @Autowired
    private AudioTemplateMapper audioTemplateMapper;

    private final Map<String, Map<String, File>> audioCache = new ConcurrentHashMap<>();

    @Override
    public String getStandardAudioPath(String dialect, String sentenceTitle) {
        if ("cos".equals(audioMode)) {
            return cosAudioService.getStandardAudioUrl(dialect, sentenceTitle);
        }

        File audioFile = findLocalAudioFile(dialect, sentenceTitle);
        if (audioFile != null) {
            return audioFile.getAbsolutePath();
        }

        return localAudioPath + "/" + dialect + "/" + sentenceTitle + ".wav";
    }

    @Override
    public boolean existsStandardAudio(String dialect, String sentenceTitle) {
        if ("cos".equals(audioMode)) {
            String directKey = dialect + "/" + sentenceTitle + ".wav";
            return cosAudioService.existsInBucket(cosConfig.getStandardBucket(), directKey);
        }

        File audioFile = findLocalAudioFile(dialect, sentenceTitle);
        boolean exists = audioFile != null && audioFile.exists();

        if (!exists) {
            log.warn("标准音频文件不存在 - 方言:{}, 例句:{}", dialect, sentenceTitle);
        }

        return exists;
    }

    @Override
    public File getStandardAudioFile(String dialect, String sentenceTitle) {
        if ("cos".equals(audioMode)) {
            File cosFile = cosAudioService.downloadStandardAudio(dialect, sentenceTitle);
            if (cosFile != null) {
                return cosFile;
            }
            log.warn("COS标准音频下载失败，回退本地查找 - 方言:{}, 例句:{}", dialect, sentenceTitle);
        }

        return findLocalAudioFile(dialect, sentenceTitle);
    }

    private File findLocalAudioFile(String dialect, String sentenceTitle) {
        Map<String, File> dialectCache = audioCache.computeIfAbsent(dialect, k -> new ConcurrentHashMap<>());
        if (dialectCache.containsKey(sentenceTitle)) {
            return dialectCache.get(sentenceTitle);
        }

        File dialectDir = new File(localAudioPath, dialect);
        if (!dialectDir.exists() || !dialectDir.isDirectory()) {
            log.debug("本地方言目录不存在: {}", dialectDir.getAbsolutePath());
            dialectCache.put(sentenceTitle, null);
            return null;
        }

        File[] allWavFiles = dialectDir.listFiles((dir, name) -> name.endsWith(".wav"));
        if (allWavFiles == null || allWavFiles.length == 0) {
            dialectCache.put(sentenceTitle, null);
            return null;
        }

        String normalizedTitle = normalizeText(sentenceTitle);

        File bestMatch = null;
        int bestScore = 0;

        for (File wavFile : allWavFiles) {
            String fileName = wavFile.getName();
            String normalizedName = normalizeText(fileName);

            if (normalizedName.equals(normalizedTitle) || normalizedName.contains(normalizedTitle)) {
                dialectCache.put(sentenceTitle, wavFile);
                return wavFile;
            }

            int score = calculateMatchScore(normalizedTitle, normalizedName);
            if (score > bestScore) {
                bestScore = score;
                bestMatch = wavFile;
            }
        }

        if (bestMatch != null && bestScore >= 50) {
            dialectCache.put(sentenceTitle, bestMatch);
            return bestMatch;
        }

        dialectCache.put(sentenceTitle, null);
        return null;
    }

    private String normalizeText(String text) {
        if (text == null) return "";
        String normalized = text.toLowerCase();
        normalized = normalized.replaceAll("[a-dA-D]\\.", "");
        normalized = normalized.replaceAll("\\.wav$", "");
        normalized = normalized.replaceAll("[？?！!。，,、：:；;\"\"''《》【】]", "");
        normalized = normalized.replaceAll("\\s+", "");
        return normalized;
    }

    private int calculateMatchScore(String title, String fileName) {
        if (title.isEmpty() || fileName.isEmpty()) return 0;

        int matchedChars = 0;
        int consecutiveMatch = 0;
        int maxConsecutive = 0;

        for (int i = 0; i < title.length(); i++) {
            char c = title.charAt(i);
            if (fileName.indexOf(c) >= 0) {
                matchedChars++;
                consecutiveMatch++;
                maxConsecutive = Math.max(maxConsecutive, consecutiveMatch);
            } else {
                consecutiveMatch = 0;
            }
        }

        int coverageScore = (matchedChars * 100) / title.length();
        int consecutiveBonus = Math.min(30, maxConsecutive * 3);
        int score = coverageScore + consecutiveBonus;

        if (fileName.contains(title)) {
            score += 20;
        }

        return Math.min(100, score);
    }

    @Override
    public List<AudioTemplate> getMultiTemplates(Long sentenceId, String usageType) {
        List<AudioTemplate> templates = audioTemplateMapper.findBySentenceAndUsage(sentenceId, usageType);
        log.info("查询多模板 - sentenceId:{}, usageType:{}, 找到{}个模板",
                 sentenceId, usageType, templates != null ? templates.size() : 0);
        return templates;
    }

    @Override
    public List<AudioTemplate> getMultiTemplatesByDialect(Long sentenceId, String dialect, String usageType) {
        List<AudioTemplate> templates = audioTemplateMapper.findBySentenceAndDialectAndUsage(
            sentenceId, dialect, usageType);
        log.info("查询多模板(按方言) - sentenceId:{}, dialect:{}, usageType:{}, 找到{}个模板",
                 sentenceId, dialect, usageType, templates != null ? templates.size() : 0);
        return templates;
    }

    @Override
    public boolean hasMultiTemplates(Long sentenceId, String usageType) {
        int count = audioTemplateMapper.countBySentenceAndUsage(sentenceId, usageType);
        return count > 0;
    }
}
