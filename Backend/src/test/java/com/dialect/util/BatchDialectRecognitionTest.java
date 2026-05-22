package com.dialect.util;

import com.dialect.entity.AudioTemplate;
import com.dialect.mapper.AudioTemplateMapper;
import com.dialect.service.CosAudioService;
import com.dialect.service.StandardAudioService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@SpringBootTest
public class BatchDialectRecognitionTest {

    @Autowired
    private XunfeiIatClient xunfeiIatClient;

    @Autowired
    private AudioTemplateMapper audioTemplateMapper;

    @Autowired
    private StandardAudioService standardAudioService;

    @Autowired
    private CosAudioService cosAudioService;

    @Value("${dialect.evaluation.standard-audio-mode:cos}")
    private String audioMode;

    @Value("${dialect.evaluation.local-audio-path:./standard_audio}")
    private String localAudioPath;

    private static final int RECOGNITION_ROUNDS = 3;
    private static final int DELAY_BETWEEN_ROUNDS_MS = 2000;
    private static final int DELAY_BETWEEN_RECORDS_MS = 1000;

    @Test
    public void recognizeAllVariantTemplates() throws Exception {
        List<AudioTemplate> templates = audioTemplateMapper.selectList(null);
        log.info("共查询到 {} 条AudioTemplate记录", templates.size());

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String sqlFilePath = "d:/graduate/sql/update_audio_template_dialect_text_" + timestamp + ".sql";

        int success = 0, fail = 0;

        try (FileWriter writer = new FileWriter(sqlFilePath)) {
            writer.write("-- 方言预识别结果 - t_audio_template\n");
            writer.write("-- 生成时间: " + LocalDateTime.now() + "\n");
            writer.write("-- 识别策略: 三次识别 + 众数选取\n");
            writer.write("-- 总记录数: " + templates.size() + "\n\n");

            for (int i = 0; i < templates.size(); i++) {
                AudioTemplate t = templates.get(i);
                log.info("[{}/{}] 处理AudioTemplate id={}, variant={}, audioPath={}",
                    i + 1, templates.size(), t.getId(), t.getVariant(), t.getAudioPath());

                try {
                    byte[] pcmData = loadAudioTemplateAudio(t);
                    if (pcmData == null) {
                        log.warn("  音频文件未找到，跳过 id={}", t.getId());
                        writer.write("-- 音频文件未找到 id=" + t.getId() + " audioPath=" + t.getAudioPath() + "\n");
                        fail++;
                        continue;
                    }

                    String dialectText = recognizeWithMajorityVote(pcmData);
                    if (dialectText == null || dialectText.trim().isEmpty()) {
                        log.warn("  识别结果为空，跳过 id={}", t.getId());
                        writer.write("-- 识别结果为空 id=" + t.getId() + "\n");
                        fail++;
                        continue;
                    }

                    String escaped = dialectText.replace("'", "\\'");
                    writer.write("UPDATE t_audio_template SET dialect_text = '" + escaped +
                        "' WHERE id = " + t.getId() + ";\n");
                    writer.flush();

                    log.info("  识别结果: {}", dialectText);
                    success++;
                } catch (Exception e) {
                    log.error("  处理失败 id={}: {}", t.getId(), e.getMessage());
                    writer.write("-- 处理失败 id=" + t.getId() + " error=" + e.getMessage() + "\n");
                    writer.flush();
                    fail++;
                }

                Thread.sleep(DELAY_BETWEEN_RECORDS_MS);
            }

            writer.write("\n-- 统计: 成功=" + success + ", 失败=" + fail + ", 总计=" + templates.size() + "\n");
        }

        log.info("=== AudioTemplate预识别完成 ===");
        log.info("成功: {}, 失败: {}, 总计: {}", success, fail, templates.size());
        log.info("SQL文件: {}", sqlFilePath);
    }

    @Test
    public void recognizeAllAudioTemplates() throws Exception {
        List<AudioTemplate> templates = audioTemplateMapper.selectList(null);
        log.info("共查询到 {} 条AudioTemplate记录", templates.size());

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String sqlFilePath = "d:/graduate/sql/update_audio_template_dialect_text_" + timestamp + ".sql";

        int success = 0, fail = 0;

        try (FileWriter writer = new FileWriter(sqlFilePath)) {
            writer.write("-- 方言预识别结果 - t_audio_template\n");
            writer.write("-- 生成时间: " + LocalDateTime.now() + "\n");
            writer.write("-- 识别策略: 三次识别 + 众数选取\n");
            writer.write("-- 总记录数: " + templates.size() + "\n\n");

            for (int i = 0; i < templates.size(); i++) {
                AudioTemplate t = templates.get(i);
                log.info("[{}/{}] 处理AudioTemplate id={}, variant={}, speaker={}, audioPath={}",
                    i + 1, templates.size(), t.getId(), t.getVariant(), t.getSpeakerName(), t.getAudioPath());

                try {
                    byte[] pcmData = loadAudioTemplateAudio(t);
                    if (pcmData == null) {
                        log.warn("  音频文件未找到，跳过 id={}", t.getId());
                        writer.write("-- 音频文件未找到 id=" + t.getId() + " audioPath=" + t.getAudioPath() + "\n");
                        fail++;
                        continue;
                    }

                    String dialectText = recognizeWithMajorityVote(pcmData);
                    if (dialectText == null || dialectText.trim().isEmpty()) {
                        log.warn("  识别结果为空，跳过 id={}", t.getId());
                        writer.write("-- 识别结果为空 id=" + t.getId() + "\n");
                        fail++;
                        continue;
                    }

                    String escaped = dialectText.replace("'", "\\'");
                    writer.write("UPDATE t_audio_template SET dialect_text = '" + escaped +
                        "' WHERE id = " + t.getId() + ";\n");
                    writer.flush();

                    log.info("  识别结果: {}", dialectText);
                    success++;
                } catch (Exception e) {
                    log.error("  处理失败 id={}: {}", t.getId(), e.getMessage());
                    writer.write("-- 处理失败 id=" + t.getId() + " error=" + e.getMessage() + "\n");
                    writer.flush();
                    fail++;
                }

                Thread.sleep(DELAY_BETWEEN_RECORDS_MS);
            }

            writer.write("\n-- 统计: 成功=" + success + ", 失败=" + fail + ", 总计=" + templates.size() + "\n");
        }

        log.info("=== AudioTemplate预识别完成 ===");
        log.info("成功: {}, 失败: {}, 总计: {}", success, fail, templates.size());
        log.info("SQL文件: {}", sqlFilePath);
    }

    private String recognizeWithMajorityVote(byte[] pcmData) throws Exception {
        String[] results = new String[RECOGNITION_ROUNDS];

        for (int round = 0; round < RECOGNITION_ROUNDS; round++) {
            results[round] = xunfeiIatClient.recognize(pcmData);
            log.info("  第{}次识别: {}", round + 1, results[round]);

            if (round < RECOGNITION_ROUNDS - 1) {
                Thread.sleep(DELAY_BETWEEN_ROUNDS_MS);
            }
        }

        return majorityVote(results[0], results[1], results[2]);
    }

    private String majorityVote(String r1, String r2, String r3) {
        String n1 = normalize(r1);
        String n2 = normalize(r2);
        String n3 = normalize(r3);

        if (n1.isEmpty() && n2.isEmpty() && n3.isEmpty()) return "";
        if (n1.isEmpty()) return pickAmongNonEmpty(r2, r3, n2, n3);
        if (n2.isEmpty()) return pickAmongNonEmpty(r1, r3, n1, n3);
        if (n3.isEmpty()) return pickAmongNonEmpty(r1, r2, n1, n2);

        if (n1.equals(n2) && n2.equals(n3)) return r1;

        if (n1.equals(n2)) return r1;
        if (n1.equals(n3)) return r1;
        if (n2.equals(n3)) return r2;

        double d1 = (editDistance(n1, n2) + editDistance(n1, n3)) / 2.0;
        double d2 = (editDistance(n2, n1) + editDistance(n2, n3)) / 2.0;
        double d3 = (editDistance(n3, n1) + editDistance(n3, n2)) / 2.0;

        if (d1 <= d2 && d1 <= d3) return r1;
        if (d2 <= d1 && d2 <= d3) return r2;
        return r3;
    }

    private String pickAmongNonEmpty(String r2, String r3, String n2, String n3) {
        if (n2.isEmpty()) return r3;
        if (n3.isEmpty()) return r2;
        if (n2.equals(n3)) return r2;
        return n2.length() >= n3.length() ? r2 : r3;
    }

    private String normalize(String text) {
        if (text == null) return "";
        return text.replaceAll("[，。！？、；：\u201c\u201d\u2018\u2019\uff08\uff09\\s,.!?;:()\"']", "").trim();
    }

    private int editDistance(String s1, String s2) {
        int m = s1.length(), n = s2.length();
        int[][] dp = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) dp[i][0] = i;
        for (int j = 0; j <= n; j++) dp[0][j] = j;
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                if (s1.charAt(i - 1) == s2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    dp[i][j] = 1 + Math.min(dp[i - 1][j - 1], Math.min(dp[i - 1][j], dp[i][j - 1]));
                }
            }
        }
        return dp[m][n];
    }

    private static final Map<String, String> VARIANT_DIR_MAP = new HashMap<>();
    static {
        VARIANT_DIR_MAP.put("wuyu_shanghai", "wuyu");
        VARIANT_DIR_MAP.put("yueyu_guangzhou", "yueyu");
    }

    private byte[] loadAudioTemplateAudio(AudioTemplate t) throws Exception {
        String audioPath = t.getAudioPath();

        if ("cos".equals(audioMode)) {
            String cosKey = convertToCosKey(audioPath);
            if (cosKey != null) {
                File cosFile = cosAudioService.downloadTestAudio(cosKey);
                if (cosFile != null && cosFile.exists()) {
                    return extractPcmFromWav(cosFile);
                }
            }
        }

        File file = new File(audioPath);
        if (file.exists()) {
            return extractPcmFromWav(file);
        }

        String altPath = audioPath.replace("/home/miaocongxin/TestAudio/", "d:/graduate/TestAudio/");
        File altFile = new File(altPath);
        if (altFile.exists()) {
            return extractPcmFromWav(altFile);
        }

        altPath = audioPath.replace("/home/miaocongxin/tester_audio/", "d:/graduate/TestAudio/");
        altFile = new File(altPath);
        if (altFile.exists()) {
            return extractPcmFromWav(altFile);
        }

        return null;
    }

    private String convertToCosKey(String audioPath) {
        if (audioPath == null) return null;
        String key = audioPath;
        for (String prefix : new String[]{
            "/home/miaocongxin/TestAudio/",
            "/home/miaocongxin/tester_audio/",
            "TestAudio/"
        }) {
            if (key.startsWith(prefix)) {
                return key.substring(prefix.length());
            }
        }
        if (!key.startsWith("/") && !key.contains(":")) {
            return key;
        }
        return null;
    }

    private byte[] extractPcmFromWav(File wavFile) throws IOException {
        byte[] allBytes = Files.readAllBytes(wavFile.toPath());
        int headerSize = 44;
        if (allBytes.length > headerSize &&
            new String(allBytes, 0, 4, "ASCII").equals("RIFF")) {
            byte[] pcm = new byte[allBytes.length - headerSize];
            System.arraycopy(allBytes, headerSize, pcm, 0, pcm.length);
            return pcm;
        }
        return allBytes;
    }

    private String extractTitleFromPath(String audioPath) {
        if (audioPath == null) return "";
        String fileName = audioPath;
        int lastSlash = Math.max(audioPath.lastIndexOf('/'), audioPath.lastIndexOf('\\'));
        if (lastSlash >= 0) {
            fileName = audioPath.substring(lastSlash + 1);
        }
        if (fileName.endsWith(".wav")) {
            fileName = fileName.substring(0, fileName.length() - 4);
        }
        return fileName;
    }

    private String normalizeFileName(String name) {
        return name.toLowerCase()
            .replaceAll("^[a-d]\\.", "")
            .replaceAll("\\.wav$", "")
            .replaceAll("[？?！!。，,、：:；;\u201c\u201d\u2018\u2019《》【】\\s]", "");
    }
}
