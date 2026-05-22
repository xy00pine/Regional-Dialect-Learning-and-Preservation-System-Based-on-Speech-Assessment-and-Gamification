package com.dialect.service.impl;

import com.dialect.config.CosConfig;
import com.dialect.service.CosAudioService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

@Slf4j
@Service
public class CosAudioServiceImpl implements CosAudioService {

    private final CosConfig cosConfig;
    private final String standardBucket;
    private final String testBucket;
    private final String materialBucket;
    private final String localCacheDir;

    public CosAudioServiceImpl(CosConfig cosConfig) {
        this.cosConfig = cosConfig;
        this.standardBucket = cosConfig.getStandardBucket();
        this.testBucket = cosConfig.getTestBucket();
        this.materialBucket = cosConfig.getMaterialBucket();
        this.localCacheDir = cosConfig.getLocalCacheDir();
    }

    public String getStandardBucket() {
        return standardBucket;
    }

    public String getTestBucket() {
        return testBucket;
    }

    public String getMaterialBucket() {
        return materialBucket;
    }

    @Override
    public File downloadStandardAudio(String dialect, String sentenceTitle) {
        String directKey = dialect + "/" + sentenceTitle + ".wav";
        log.info("COS标准音频下载: dialect={}, title={}, directKey={}", dialect, sentenceTitle, directKey);
        File file = downloadFromBucket(standardBucket, directKey);
        if (file != null) return file;

        String prefix = dialect + "/";
        String matchedKey = findKeyByListing(standardBucket, prefix, sentenceTitle);
        if (matchedKey != null) {
            return downloadFromBucket(standardBucket, matchedKey);
        }

        log.warn("COS标准音频未找到: dialect={}, title={}, 尝试回退本地", dialect, sentenceTitle);
        return null;
    }

    @Override
    public File downloadTestAudio(String cosKey) {
        return downloadFromBucket(testBucket, cosKey);
    }

    @Override
    public File downloadFromBucket(String bucket, String cosKey) {
        try {
            Path localPath = Paths.get(localCacheDir, bucket, cosKey);
            File localFile = localPath.toFile();

            if (localFile.exists() && localFile.length() > 0) {
                log.debug("COS缓存命中: bucket={}, key={}", bucket, cosKey);
                return localFile;
            }

            Path parentDir = localPath.getParent();
            if (!parentDir.toFile().exists()) {
                Files.createDirectories(parentDir);
            }

            String url = String.format("https://%s.cos.%s.myqcloud.com/%s",
                bucket, cosConfig.getRegion(), encodeCosKey(cosKey));

            log.debug("COS下载: url={}", url);
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);
            conn.setRequestMethod("GET");

            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                try (InputStream is = conn.getInputStream()) {
                    Files.copy(is, localPath, StandardCopyOption.REPLACE_EXISTING);
                }
                if (localFile.exists() && localFile.length() > 0) {
                    log.info("COS下载成功: bucket={}, key={}, size={}", bucket, cosKey, localFile.length());
                    return localFile;
                }
            } else if (responseCode == 404) {
                log.warn("COS文件不存在: bucket={}, key={}", bucket, cosKey);
                return null;
            } else {
                log.warn("COS下载失败: bucket={}, key={}, httpCode={}", bucket, cosKey, responseCode);
                return null;
            }
        } catch (Exception e) {
            log.error("COS下载异常: bucket={}, key={}, error={}", bucket, cosKey, e.getMessage());
            return null;
        }
        return null;
    }

    @Override
    public boolean existsInBucket(String bucket, String cosKey) {
        try {
            String url = String.format("https://%s.cos.%s.myqcloud.com/%s",
                bucket, cosConfig.getRegion(), encodeCosKey(cosKey));
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            int code = conn.getResponseCode();
            conn.disconnect();
            return code == 200;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String getStandardAudioUrl(String dialect, String sentenceTitle) {
        String cosKey = dialect + "/" + sentenceTitle + ".wav";
        return String.format("https://%s.cos.%s.myqcloud.com/%s",
            standardBucket, cosConfig.getRegion(), encodeCosKey(cosKey));
    }

    @Override
    public String getTestAudioUrl(String cosKey) {
        return String.format("https://%s.cos.%s.myqcloud.com/%s",
            testBucket, cosConfig.getRegion(), encodeCosKey(cosKey));
    }

    @Override
    public List<String> listAllKeys(String bucket) {
        List<String> allKeys = new ArrayList<>();
        String marker = null;
        try {
            do {
                StringBuilder urlBuilder = new StringBuilder();
                urlBuilder.append(String.format("https://%s.cos.%s.myqcloud.com/?max-keys=1000",
                    bucket, cosConfig.getRegion()));
                if (marker != null) {
                    urlBuilder.append("&marker=").append(encodeCosKey(marker));
                }

                HttpURLConnection conn = (HttpURLConnection) new URL(urlBuilder.toString()).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                if (conn.getResponseCode() != 200) {
                    log.warn("COS列举文件失败: bucket={}, httpCode={}", bucket, conn.getResponseCode());
                    break;
                }

                String xml;
                try (InputStream is = conn.getInputStream()) {
                    xml = new String(is.readAllBytes(), "UTF-8");
                }

                List<String> keys = extractKeysFromXml(xml);
                allKeys.addAll(keys);

                boolean isTruncated = xml.contains("<IsTruncated>true</IsTruncated>");
                if (isTruncated && !keys.isEmpty()) {
                    marker = keys.get(keys.size() - 1);
                } else {
                    marker = null;
                }
            } while (marker != null);
        } catch (Exception e) {
            log.error("COS列举文件异常: bucket={}, error={}", bucket, e.getMessage());
        }
        log.info("COS列举文件完成: bucket={}, 总数={}", bucket, allKeys.size());
        return allKeys;
    }

    @Override
    public Map<String, Long> countByPrefix(String bucket, int prefixSegments) {
        List<String> keys = listAllKeys(bucket);
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String key : keys) {
            String[] parts = key.split("/");
            String prefix;
            if (parts.length >= prefixSegments) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < prefixSegments; i++) {
                    if (i > 0) sb.append(":");
                    sb.append(parts[i]);
                }
                prefix = sb.toString();
            } else {
                prefix = key.replace("/", ":");
            }
            counts.merge(prefix, 1L, Long::sum);
        }
        return counts;
    }

    private String findKeyByListing(String bucket, String prefix, String sentenceTitle) {
        try {
            String url = String.format("https://%s.cos.%s.myqcloud.com/?prefix=%s&max-keys=200",
                bucket, cosConfig.getRegion(), encodeCosKey(prefix));

            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);

            if (conn.getResponseCode() != 200) return null;

            String xml;
            try (InputStream is = conn.getInputStream()) {
                xml = new String(is.readAllBytes(), "UTF-8");
            }

            String normalizedTitle = normalizeText(sentenceTitle);
            String bestMatch = null;
            int bestScore = 0;

            for (String key : extractKeysFromXml(xml)) {
                if (!key.endsWith(".wav")) continue;
                String fileName = key.substring(key.lastIndexOf('/') + 1);
                String normalizedName = normalizeText(fileName);

                if (normalizedName.equals(normalizedTitle) || normalizedName.contains(normalizedTitle)) {
                    return key;
                }

                int score = calculateMatchScore(normalizedTitle, normalizedName);
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = key;
                }
            }

            if (bestMatch != null && bestScore >= 50) {
                log.info("COS标准音频模糊匹配: {} -> {} (score={})", sentenceTitle, bestMatch, bestScore);
                return bestMatch;
            }
        } catch (Exception e) {
            log.warn("COS列举文件失败: prefix={}, error={}", prefix, e.getMessage());
        }
        return null;
    }

    private List<String> extractKeysFromXml(String xml) {
        List<String> keys = new ArrayList<>();
        String tag = "<Key>";
        String endTag = "</Key>";
        int start = 0;
        while ((start = xml.indexOf(tag, start)) != -1) {
            int end = xml.indexOf(endTag, start + tag.length());
            if (end == -1) break;
            keys.add(xml.substring(start + tag.length(), end));
            start = end + endTag.length();
        }
        return keys;
    }

    private String encodeCosKey(String key) {
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < key.length(); i++) {
                char c = key.charAt(i);
                if (c > 127 || c == ' ' || c == '?' || c == '#' || c == '%') {
                    sb.append(java.net.URLEncoder.encode(String.valueOf(c), "UTF-8"));
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return key;
        }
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
}
