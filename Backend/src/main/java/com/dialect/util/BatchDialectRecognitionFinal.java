package com.dialect.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BatchDialectRecognitionFinal {

    private static final String APP_ID = "bc744b62";
    private static final String API_SECRET = "YTMzZTFkOGFkZGNlOWYyMDViNDg2OTRk";
    private static final String API_KEY = "4b4ebb4f7172797c4b51e1f37f77ed47";
    private static final String WS_URL = "wss://iat.cn-huabei-1.xf-yun.com/v1";

    private static final String AUDIO_ROOT = "d:/graduate/standard_audio";
    private static final String ORIGINAL_SQL = "d:/graduate/sql/update_variant_template_dialect_text_20260410_082508.sql";

    private static final int FRAME_SIZE = 1280;
    private static final int FRAME_INTERVAL_MS = 40;

    private static final Map<String, String> VARIANT_DIR_MAP = new HashMap<>();
    static {
        VARIANT_DIR_MAP.put("wuyu_shanghai", "wuyu");
        VARIANT_DIR_MAP.put("yueyu_guangzhou", "yueyu");
    }

    private static final Pattern FAIL_PATTERN = Pattern.compile(
        "^-- (处理失败|识别结果为空|PCM数据为空|重试失败|识别结果仍为空) variant=(\\S+) file=(.+?) error=(.*)$"
    );

    public static void main(String[] args) throws Exception {
        System.out.println("=== 方言预识别最终修复工具（单次识别） ===");

        List<FailEntry> failedEntries = parseFailedEntries();
        System.out.println("找到 " + failedEntries.size() + " 条失败记录\n");

        if (failedEntries.isEmpty()) {
            System.out.println("没有需要修复的记录！");
            return;
        }

        Map<String, String> results = new LinkedHashMap<>();

        for (int i = 0; i < failedEntries.size(); i++) {
            FailEntry entry = failedEntries.get(i);
            System.out.println("[" + (i + 1) + "/" + failedEntries.size() + "] " +
                entry.variant + " / " + entry.fileName);

            String dirName = VARIANT_DIR_MAP.getOrDefault(entry.variant, entry.variant);
            File wavFile = new File(AUDIO_ROOT, dirName + "/" + entry.fileName);

            if (!wavFile.exists()) {
                System.out.println("  ⚠️ 文件不存在: " + wavFile.getAbsolutePath());
                results.put(entry.key(), null);
                continue;
            }

            try {
                byte[] pcmData = extractPcmFromWav(wavFile);
                if (pcmData == null || pcmData.length == 0) {
                    System.out.println("  ⚠️ PCM数据为空");
                    results.put(entry.key(), null);
                    continue;
                }

                int maxPcmSize = 16000 * 2 * 10;
                if (pcmData.length > maxPcmSize) {
                    System.out.println("  截取前10秒: " + pcmData.length + " -> " + maxPcmSize + " bytes");
                    pcmData = Arrays.copyOf(pcmData, maxPcmSize);
                }

                String dialectText = recognize(pcmData);
                if (dialectText == null || dialectText.trim().isEmpty()) {
                    System.out.println("  ⚠️ 识别结果为空");
                    results.put(entry.key(), null);
                } else {
                    System.out.println("  ✅ " + dialectText);
                    results.put(entry.key(), dialectText);
                }
            } catch (Exception e) {
                System.out.println("  ❌ 识别失败: " + e.getMessage());
                results.put(entry.key(), null);
            }

            Thread.sleep(1500);
        }

        System.out.println("\n=== 识别完成，开始合并 ===");
        mergeResults(results);
    }

    private static List<FailEntry> parseFailedEntries() throws IOException {
        List<FailEntry> entries = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(ORIGINAL_SQL), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher m = FAIL_PATTERN.matcher(line);
                if (m.matches()) {
                    entries.add(new FailEntry(m.group(2), m.group(3)));
                }
            }
        }
        return entries;
    }

    private static void mergeResults(Map<String, String> results) throws IOException {
        String mergedPath = ORIGINAL_SQL.replace(".sql", "_final_merged.sql");
        int replaced = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(ORIGINAL_SQL), StandardCharsets.UTF_8));
             OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(mergedPath), StandardCharsets.UTF_8)) {

            String line;
            while ((line = reader.readLine()) != null) {
                Matcher m = FAIL_PATTERN.matcher(line);
                if (m.matches()) {
                    String variant = m.group(2);
                    String fileName = m.group(3);
                    String key = variant + "|" + fileName;
                    String dialectText = results.get(key);

                    if (dialectText != null && !dialectText.trim().isEmpty()) {
                        String dirName = VARIANT_DIR_MAP.getOrDefault(variant, variant);
                        String audioPathLike = "/standard_audio/" + dirName + "/" + fileName;
                        String escaped = dialectText.replace("'", "\\'");
                        writer.write("UPDATE t_variant_template SET dialect_text = '" + escaped +
                            "' WHERE variant = '" + variant +
                            "' AND audio_path = '" + audioPathLike.replace("'", "\\'") + "';\n");
                        replaced++;
                    } else {
                        writer.write(line + "\n");
                    }
                } else if (line.startsWith("-- 统计:")) {
                    int origSuccess = countUpdatesInFile(ORIGINAL_SQL);
                    int newSuccess = origSuccess + replaced;
                    int total = 604;
                    int stillFail = total - newSuccess;
                    writer.write("-- 统计: 成功=" + newSuccess + ", 失败=" + stillFail +
                        ", 总计=" + total + "\n");
                } else {
                    writer.write(line + "\n");
                }
            }
        }

        String backupPath = ORIGINAL_SQL.replace(".sql", "_backup2.sql");
        Files.copy(new File(ORIGINAL_SQL).toPath(), new File(backupPath).toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.copy(new File(mergedPath).toPath(), new File(ORIGINAL_SQL).toPath(), StandardCopyOption.REPLACE_EXISTING);
        new File(mergedPath).delete();

        int finalSuccess = countUpdatesInFile(ORIGINAL_SQL);
        int finalFail = 604 - finalSuccess;

        System.out.println("\n=== 最终合并完成 ===");
        System.out.println("本次修复: " + replaced + " 条");
        System.out.println("最终统计: 成功=" + finalSuccess + ", 失败=" + finalFail + ", 总计=604");
        System.out.println("备份文件: " + backupPath);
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

    private static String recognize(byte[] audioData) throws Exception {
        String authUrl = buildAuthUrl();

        TreeMap<Integer, String> sentenceMap = new TreeMap<>();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Integer> errorCode = new AtomicReference<>(null);

        HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

        WebSocket ws = client.newWebSocketBuilder()
            .buildAsync(URI.create(authUrl), new WebSocket.Listener() {
                StringBuilder messageBuffer = new StringBuilder();

                @Override
                public void onOpen(WebSocket webSocket) {
                    sendFirstFrame(webSocket, audioData);
                    sendAudioFrames(webSocket, audioData);
                    sendLastFrame(webSocket);
                    webSocket.request(1);
                }

                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    messageBuffer.append(data);
                    if (!last) { webSocket.request(1); return null; }
                    String response = messageBuffer.toString();
                    messageBuffer.setLength(0);

                    try {
                        com.fasterxml.jackson.databind.JsonNode node =
                            new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);
                        if (node.has("header")) {
                            int code = node.get("header").path("code").asInt(-1);
                            int status = node.get("header").path("status").asInt(-1);
                            if (code != 0) { errorCode.set(code); latch.countDown(); }
                            if (status == 2) { latch.countDown(); }
                        }
                        if (node.has("payload")) {
                            com.fasterxml.jackson.databind.JsonNode payload = node.get("payload");
                            if (payload.has("result")) {
                                com.fasterxml.jackson.databind.JsonNode resultNode = payload.get("result");
                                if (resultNode.has("text")) {
                                    String base64Text = resultNode.get("text").asText();
                                    byte[] decodedBytes = Base64.getDecoder().decode(base64Text);
                                    String decodedStr = new String(decodedBytes, StandardCharsets.UTF_8);
                                    com.fasterxml.jackson.databind.JsonNode textJson =
                                        new com.fasterxml.jackson.databind.ObjectMapper().readTree(decodedStr);
                                    StringBuilder sb = new StringBuilder();
                                    if (textJson.has("ws")) {
                                        for (com.fasterxml.jackson.databind.JsonNode wsItem : textJson.get("ws")) {
                                            if (wsItem.has("cw")) {
                                                for (com.fasterxml.jackson.databind.JsonNode cwItem : wsItem.get("cw")) {
                                                    if (cwItem.has("w")) sb.append(cwItem.get("w").asText());
                                                }
                                            }
                                        }
                                    }
                                    String text = sb.toString();
                                    int sn = textJson.path("sn").asInt(0);
                                    String pgs = textJson.path("pgs").asText("");
                                    if ("rpl".equals(pgs) && textJson.has("rg")) {
                                        com.fasterxml.jackson.databind.JsonNode rg = textJson.get("rg");
                                        if (rg.isArray() && rg.size() >= 2) {
                                            int rgStart = rg.get(0).asInt();
                                            int rgEnd = rg.get(1).asInt();
                                            for (int i = rgStart; i <= rgEnd; i++) sentenceMap.remove(i);
                                        }
                                    }
                                    if (!text.isEmpty()) sentenceMap.put(sn, text);
                                }
                            }
                        }
                    } catch (Exception e) { /* ignore */ }
                    webSocket.request(1);
                    return null;
                }

                @Override
                public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                    latch.countDown(); return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    latch.countDown();
                }
            }).get(20, TimeUnit.SECONDS);

        latch.await(45, TimeUnit.SECONDS);

        if (errorCode.get() != null) {
            throw new RuntimeException("讯飞返回错误码: " + errorCode.get());
        }

        StringBuilder finalText = new StringBuilder();
        for (Map.Entry<Integer, String> entry : sentenceMap.entrySet()) {
            finalText.append(entry.getValue());
        }
        return finalText.toString().trim();
    }

    private static String buildAuthUrl() throws Exception {
        URI uri = new URI(WS_URL);
        String host = uri.getHost();
        String path = uri.getRawPath();
        long timestamp = System.currentTimeMillis() / 1000;
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
        String date = sdf.format(new Date(timestamp * 1000));
        String signatureOrigin = "host: " + host + "\ndate: " + date + "\nGET " + path + " HTTP/1.1";
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(API_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = Base64.getEncoder().encodeToString(mac.doFinal(signatureOrigin.getBytes(StandardCharsets.UTF_8)));
        String authorization = String.format("api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"",
            API_KEY, "hmac-sha256", "host date request-line", signature);
        String authorizationBase64 = Base64.getEncoder().encodeToString(authorization.getBytes(StandardCharsets.UTF_8));
        return WS_URL + "?authorization=" + URLEncoder.encode(authorizationBase64, "UTF-8")
            + "&date=" + URLEncoder.encode(date, "UTF-8")
            + "&host=" + URLEncoder.encode(host, "UTF-8");
    }

    private static void sendFirstFrame(WebSocket ws, byte[] audioData) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", APP_ID); header.put("status", 0);
            com.fasterxml.jackson.databind.node.ObjectNode resultParam = mapper.createObjectNode();
            resultParam.put("encoding", "utf8"); resultParam.put("compress", "raw"); resultParam.put("format", "json");
            com.fasterxml.jackson.databind.node.ObjectNode iatParam = mapper.createObjectNode();
            iatParam.put("language", "zh_cn"); iatParam.put("accent", "mulacc"); iatParam.put("domain", "slm");
            iatParam.put("eos", 1800); iatParam.put("dwa", "wpgs"); iatParam.put("ptt", 1); iatParam.put("nunum", 1);
            iatParam.set("result", resultParam);
            com.fasterxml.jackson.databind.node.ObjectNode parameter = mapper.createObjectNode();
            parameter.set("iat", iatParam);
            int firstChunkSize = Math.min(FRAME_SIZE, audioData.length);
            byte[] firstChunk = new byte[firstChunkSize];
            System.arraycopy(audioData, 0, firstChunk, 0, firstChunkSize);
            com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
            audio.put("encoding", "raw"); audio.put("sample_rate", 16000); audio.put("channels", 1);
            audio.put("bit_depth", 16); audio.put("status", 0); audio.put("seq", 0);
            audio.put("audio", Base64.getEncoder().encodeToString(firstChunk));
            com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
            payload.set("audio", audio);
            com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
            frame.set("header", header); frame.set("parameter", parameter); frame.set("payload", payload);
            ws.sendText(mapper.writeValueAsString(frame), true);
        } catch (Exception e) { System.err.println("发送首帧失败: " + e.getMessage()); }
    }

    private static void sendAudioFrames(WebSocket ws, byte[] audioData) {
        int seq = 1, offset = FRAME_SIZE;
        while (offset < audioData.length) {
            int end = Math.min(offset + FRAME_SIZE, audioData.length);
            byte[] chunk = new byte[end - offset];
            System.arraycopy(audioData, offset, chunk, 0, chunk.length);
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
                header.put("app_id", APP_ID); header.put("status", 1);
                com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
                audio.put("encoding", "raw"); audio.put("sample_rate", 16000); audio.put("channels", 1);
                audio.put("bit_depth", 16); audio.put("status", 1); audio.put("seq", seq);
                audio.put("audio", Base64.getEncoder().encodeToString(chunk));
                com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
                payload.set("audio", audio);
                com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
                frame.set("header", header); frame.set("payload", payload);
                ws.sendText(mapper.writeValueAsString(frame), true);
            } catch (Exception e) { /* ignore */ }
            offset = end; seq++;
            try { Thread.sleep(FRAME_INTERVAL_MS); } catch (InterruptedException ignored) {}
        }
    }

    private static void sendLastFrame(WebSocket ws) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", APP_ID); header.put("status", 2);
            com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
            audio.put("encoding", "raw"); audio.put("sample_rate", 16000); audio.put("channels", 1);
            audio.put("bit_depth", 16); audio.put("status", 2); audio.put("audio", "");
            com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
            payload.set("audio", audio);
            com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
            frame.set("header", header); frame.set("payload", payload);
            ws.sendText(mapper.writeValueAsString(frame), true);
        } catch (Exception e) { System.err.println("发送末帧失败: " + e.getMessage()); }
    }

    private static byte[] extractPcmFromWav(File wavFile) throws IOException {
        byte[] allBytes = Files.readAllBytes(wavFile.toPath());
        int headerSize = 44;
        if (allBytes.length > headerSize && new String(allBytes, 0, 4, "ASCII").equals("RIFF")) {
            byte[] pcm = new byte[allBytes.length - headerSize];
            System.arraycopy(allBytes, headerSize, pcm, 0, pcm.length);
            return pcm;
        }
        return allBytes;
    }

    private static class FailEntry {
        String variant; String fileName;
        FailEntry(String variant, String fileName) { this.variant = variant; this.fileName = fileName; }
        String key() { return variant + "|" + fileName; }
    }
}
