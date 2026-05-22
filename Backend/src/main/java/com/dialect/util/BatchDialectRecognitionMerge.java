package com.dialect.util;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BatchDialectRecognitionMerge {

    private static final String ORIGINAL_SQL = "d:/graduate/sql/update_variant_template_dialect_text_20260410_082508.sql";
    private static final String RETRY_SQL = "d:/graduate/sql/retry_dialect_text_20260410_154843.sql";

    private static final Pattern FAIL_PATTERN = Pattern.compile(
        "^-- (处理失败|识别结果为空|PCM数据为空) variant=(\\S+) file=(.+?) error=(.*)$"
    );

    public static void main(String[] args) throws Exception {
        System.out.println("=== 方言预识别结果合并工具 ===");
        System.out.println("原始SQL: " + ORIGINAL_SQL);
        System.out.println("重试SQL: " + RETRY_SQL);

        List<String> retryUpdates = loadRetryUpdates();
        System.out.println("读取到 " + retryUpdates.size() + " 条成功的重试记录\n");

        if (retryUpdates.isEmpty()) {
            System.out.println("没有需要合并的记录！");
            return;
        }

        String mergedPath = ORIGINAL_SQL.replace(".sql", "_merged.sql");

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(ORIGINAL_SQL), StandardCharsets.UTF_8));
             OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(mergedPath), StandardCharsets.UTF_8)) {

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("-- 处理失败 ") || line.startsWith("-- 识别结果为空 ") ||
                    line.startsWith("-- PCM数据为空 ")) {
                    Matcher m = FAIL_PATTERN.matcher(line);
                    if (m.matches()) {
                        String variant = m.group(2);
                        String fileName = m.group(3);
                        String audioPathLike = "/standard_audio/" + variant + "/" + fileName;

                        String replacement = findReplacement(retryUpdates, variant, audioPathLike);
                        if (replacement != null) {
                            writer.write(replacement + "\n");
                        } else {
                            writer.write(line + "\n");
                        }
                    } else {
                        writer.write(line + "\n");
                    }
                } else if (line.startsWith("-- 统计:")) {
                    int origSuccess = countUpdatesInFile(ORIGINAL_SQL);
                    int newSuccess = origSuccess + retryUpdates.size();
                    int total = 604;
                    int stillFail = total - newSuccess;
                    writer.write("-- 统计: 成功=" + newSuccess + ", 失败=" + stillFail +
                        ", 总计=" + total + " (含重试修复" + retryUpdates.size() + "条)\n");
                } else {
                    writer.write(line + "\n");
                }
            }
        }

        String backupPath = ORIGINAL_SQL.replace(".sql", "_backup.sql");
        Files.copy(new File(ORIGINAL_SQL).toPath(), new File(backupPath).toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(new File(mergedPath).toPath(), new File(ORIGINAL_SQL).toPath(), StandardCopyOption.REPLACE_EXISTING);
        new File(mergedPath).delete();

        System.out.println("\n=== 合并完成 ===");
        System.out.println("原文件已备份: " + backupPath);
        System.out.println("已更新原文件: " + ORIGINAL_SQL);
        System.out.println("合并成功的记录: " + retryUpdates.size() + " 条");

        int finalSuccess = countUpdatesInFile(ORIGINAL_SQL);
        int finalFail = 604 - finalSuccess;
        System.out.println("最终统计: 成功=" + finalSuccess + ", 失败=" + finalFail + ", 总计=604");
    }

    private static List<String> loadRetryUpdates() throws IOException {
        List<String> updates = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(RETRY_SQL), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("UPDATE ")) {
                    updates.add(line);
                }
            }
        }

        return updates;
    }

    private static String findReplacement(List<String> retryUpdates, String variant, String audioPathLike) {
        for (String update : retryUpdates) {
            if (update.contains("variant = '" + variant + "'") &&
                update.contains(audioPathLike.replace("'", "\\'"))) {
                return update;
            }
        }
        return null;
    }

    private static int countUpdatesInFile(String filePath) throws IOException {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(filePath), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("UPDATE ")) count++;
            }
        }
        return count;
    }
}
