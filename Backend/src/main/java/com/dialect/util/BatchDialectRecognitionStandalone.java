package com.dialect.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class BatchDialectRecognitionStandalone {

    private static final String APP_ID = "bc744b62";
    private static final String API_SECRET = "YTMzZTFkOGFkZGNlOWYyMDViNDg2OTRk";
    private static final String API_KEY = "4b4ebb4f7172797c4b51e1f37f77ed47";
    private static final String WS_URL = "wss://iat.cn-huabei-1.xf-yun.com/v1";

    private static final String AUDIO_ROOT = "d:/graduate/standard_audio";
    private static final String SQL_OUTPUT_DIR = "d:/graduate/sql";

    private static final int RECOGNITION_ROUNDS = 3;
    private static final int DELAY_BETWEEN_ROUNDS_MS = 2000;
    private static final int DELAY_BETWEEN_RECORDS_MS = 1000;
    private static final int FRAME_SIZE = 1280;
    private static final int FRAME_INTERVAL_MS = 40;

    private static final Map<String, String> DIR_TO_VARIANT = new LinkedHashMap<>();
    static {
        DIR_TO_VARIANT.put("henan_lingbao", "henan_lingbao");
        DIR_TO_VARIANT.put("henan_kaifeng", "henan_kaifeng");
        DIR_TO_VARIANT.put("henan_luoyang", "henan_luoyang");
        DIR_TO_VARIANT.put("henan_zhengzhou", "henan_zhengzhou");
        DIR_TO_VARIANT.put("henan_shangqiu", "henan_shangqiu");
        DIR_TO_VARIANT.put("sichuan_chengdu", "sichuan_chengdu");
        DIR_TO_VARIANT.put("sichuan_leshan", "sichuan_leshan");
        DIR_TO_VARIANT.put("sichuan_yibin", "sichuan_yibin");
        DIR_TO_VARIANT.put("sichuan_zigong", "sichuan_zigong");
        DIR_TO_VARIANT.put("sichuan_yaan", "sichuan_yaan");
        DIR_TO_VARIANT.put("wuyu", "wuyu_shanghai");
        DIR_TO_VARIANT.put("yueyu", "yueyu_guangzhou");
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== 方言预识别工具（独立版） ===");
        System.out.println("音频根目录: " + AUDIO_ROOT);
        System.out.println("识别策略: 三次识别 + 众数选取");
        System.out.println();

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String sqlFilePath = SQL_OUTPUT_DIR + "/update_variant_template_dialect_text_" + timestamp + ".sql";

        List<AudioEntry> allEntries = scanAudioFiles();
        System.out.println("共扫描到 " + allEntries.size() + " 个音频文件\n");

        int success = 0, fail = 0;

        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(sqlFilePath), StandardCharsets.UTF_8)) {
            writer.write("-- 方言预识别结果 - t_variant_template\n");
            writer.write("-- 生成时间: " + LocalDateTime.now() + "\n");
            writer.write("-- 识别策略: 三次识别 + 众数选取\n");
            writer.write("-- 总文件数: " + allEntries.size() + "\n\n");

            for (int i = 0; i < allEntries.size(); i++) {
                AudioEntry entry = allEntries.get(i);
                System.out.println("[" + (i + 1) + "/" + allEntries.size() + "] " +
                    entry.variant + " / " + entry.sentenceTitle);

                try {
                    byte[] pcmData = extractPcmFromWav(entry.wavFile);
                    if (pcmData == null || pcmData.length == 0) {
                        System.out.println("  ⚠️ PCM数据为空，跳过");
                        writer.write("-- PCM数据为空 variant=" + entry.variant +
                            " file=" + entry.wavFile.getName() + "\n");
                        writer.flush();
                        fail++;
                        continue;
                    }

                    String dialectText = recognizeWithMajorityVote(pcmData);
                    if (dialectText == null || dialectText.trim().isEmpty()) {
                        System.out.println("  ⚠️ 识别结果为空，跳过");
                        writer.write("-- 识别结果为空 variant=" + entry.variant +
                            " file=" + entry.wavFile.getName() + "\n");
                        writer.flush();
                        fail++;
                        continue;
                    }

                    String escaped = dialectText.replace("'", "\\'");
                    String audioPathLike = "/standard_audio/" + entry.dirName + "/" + entry.wavFile.getName();
                    writer.write("UPDATE t_variant_template SET dialect_text = '" + escaped +
                        "' WHERE variant = '" + entry.variant +
                        "' AND audio_path = '" + audioPathLike.replace("'", "\\'") + "';\n");
                    writer.flush();

                    System.out.println("  ✅ " + dialectText);
                    success++;
                } catch (Exception e) {
                    System.out.println("  ❌ 处理失败: " + e.getMessage());
                    writer.write("-- 处理失败 variant=" + entry.variant +
                        " file=" + entry.wavFile.getName() + " error=" + e.getMessage() + "\n");
                    writer.flush();
                    fail++;
                }

                Thread.sleep(DELAY_BETWEEN_RECORDS_MS);
            }

            writer.write("\n-- 统计: 成功=" + success + ", 失败=" + fail +
                ", 总计=" + allEntries.size() + "\n");
        }

        System.out.println("\n=== 预识别完成 ===");
        System.out.println("成功: " + success + ", 失败: " + fail + ", 总计: " + allEntries.size());
        System.out.println("SQL文件: " + sqlFilePath);
    }

    private static List<AudioEntry> scanAudioFiles() {
        List<AudioEntry> entries = new ArrayList<>();
        File root = new File(AUDIO_ROOT);
        if (!root.exists() || !root.isDirectory()) {
            System.err.println("音频根目录不存在: " + AUDIO_ROOT);
            return entries;
        }

        for (Map.Entry<String, String> mapping : DIR_TO_VARIANT.entrySet()) {
            String dirName = mapping.getKey();
            String variant = mapping.getValue();
            File dir = new File(root, dirName);

            if (!dir.exists() || !dir.isDirectory()) {
                System.out.println("⚠️ 目录不存在: " + dirName);
                continue;
            }

            File[] wavFiles = dir.listFiles((d, name) ->
                name.endsWith(".wav") && !name.contains("副本"));

            if (wavFiles == null) continue;

            for (File wav : wavFiles) {
                String sentenceTitle = wav.getName();
                if (sentenceTitle.endsWith(".wav")) {
                    sentenceTitle = sentenceTitle.substring(0, sentenceTitle.length() - 4);
                }
                entries.add(new AudioEntry(dirName, variant, sentenceTitle, wav));
            }
        }

        entries.sort(Comparator.comparing((AudioEntry e) -> e.variant)
            .thenComparing(e -> e.sentenceTitle));
        return entries;
    }

    private static String recognizeWithMajorityVote(byte[] pcmData) throws Exception {
        String[] results = new String[RECOGNITION_ROUNDS];

        for (int round = 0; round < RECOGNITION_ROUNDS; round++) {
            results[round] = recognize(pcmData);
            System.out.println("  第" + (round + 1) + "次: " + results[round]);

            if (round < RECOGNITION_ROUNDS - 1) {
                Thread.sleep(DELAY_BETWEEN_ROUNDS_MS);
            }
        }

        return majorityVote(results[0], results[1], results[2]);
    }

    private static String majorityVote(String r1, String r2, String r3) {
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

    private static String pickAmongNonEmpty(String r2, String r3, String n2, String n3) {
        if (n2.isEmpty()) return r3;
        if (n3.isEmpty()) return r2;
        if (n2.equals(n3)) return r2;
        return n2.length() >= n3.length() ? r2 : r3;
    }

    private static String normalize(String text) {
        if (text == null) return "";
        return text.replaceAll("[，。！？、；：\u201c\u201d\u2018\u2019\uff08\uff09\\s,.!?;:()\"']", "").trim();
    }

    private static int editDistance(String s1, String s2) {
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

    private static String recognize(byte[] audioData) throws Exception {
        String authUrl = buildAuthUrl();

        TreeMap<Integer, String> sentenceMap = new TreeMap<>();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Integer> errorCode = new AtomicReference<>(null);

        HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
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
                    if (!last) {
                        webSocket.request(1);
                        return null;
                    }
                    String response = messageBuffer.toString();
                    messageBuffer.setLength(0);

                    try {
                        com.fasterxml.jackson.databind.JsonNode node =
                            new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);

                        if (node.has("header")) {
                            com.fasterxml.jackson.databind.JsonNode header = node.get("header");
                            int code = header.path("code").asInt(-1);
                            int status = header.path("status").asInt(-1);

                            if (code != 0) {
                                errorCode.set(code);
                                latch.countDown();
                            }
                            if (status == 2) {
                                latch.countDown();
                            }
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
                                                    if (cwItem.has("w")) {
                                                        sb.append(cwItem.get("w").asText());
                                                    }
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
                                            for (int i = rgStart; i <= rgEnd; i++) {
                                                sentenceMap.remove(i);
                                            }
                                        }
                                    }
                                    if (!text.isEmpty()) {
                                        sentenceMap.put(sn, text);
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        // ignore
                    }

                    webSocket.request(1);
                    return null;
                }

                @Override
                public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                    latch.countDown();
                    return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    latch.countDown();
                }
            }).get(15, TimeUnit.SECONDS);

        boolean completed = latch.await(30, TimeUnit.SECONDS);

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

        String signatureOrigin = "host: " + host + "\n" +
            "date: " + date + "\n" +
            "GET " + path + " HTTP/1.1";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(API_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = Base64.getEncoder().encodeToString(
            mac.doFinal(signatureOrigin.getBytes(StandardCharsets.UTF_8)));

        String authorization = String.format(
            "api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"",
            API_KEY, "hmac-sha256", "host date request-line", signature);

        String authorizationBase64 = Base64.getEncoder().encodeToString(
            authorization.getBytes(StandardCharsets.UTF_8));

        return WS_URL + "?authorization=" + URLEncoder.encode(authorizationBase64, "UTF-8")
            + "&date=" + URLEncoder.encode(date, "UTF-8")
            + "&host=" + URLEncoder.encode(host, "UTF-8");
    }

    private static void sendFirstFrame(WebSocket ws, byte[] audioData) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", APP_ID);
            header.put("status", 0);

            com.fasterxml.jackson.databind.node.ObjectNode resultParam = mapper.createObjectNode();
            resultParam.put("encoding", "utf8");
            resultParam.put("compress", "raw");
            resultParam.put("format", "json");

            com.fasterxml.jackson.databind.node.ObjectNode iatParam = mapper.createObjectNode();
            iatParam.put("language", "zh_cn");
            iatParam.put("accent", "mulacc");
            iatParam.put("domain", "slm");
            iatParam.put("eos", 1800);
            iatParam.put("dwa", "wpgs");
            iatParam.put("ptt", 1);
            iatParam.put("nunum", 1);
            iatParam.set("result", resultParam);

            com.fasterxml.jackson.databind.node.ObjectNode parameter = mapper.createObjectNode();
            parameter.set("iat", iatParam);

            int firstChunkSize = Math.min(FRAME_SIZE, audioData.length);
            byte[] firstChunk = new byte[firstChunkSize];
            System.arraycopy(audioData, 0, firstChunk, 0, firstChunkSize);

            com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
            audio.put("encoding", "raw");
            audio.put("sample_rate", 16000);
            audio.put("channels", 1);
            audio.put("bit_depth", 16);
            audio.put("status", 0);
            audio.put("seq", 0);
            audio.put("audio", Base64.getEncoder().encodeToString(firstChunk));

            com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
            payload.set("audio", audio);

            com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
            frame.set("header", header);
            frame.set("parameter", parameter);
            frame.set("payload", payload);

            ws.sendText(mapper.writeValueAsString(frame), true);
        } catch (Exception e) {
            System.err.println("发送首帧失败: " + e.getMessage());
        }
    }

    private static void sendAudioFrames(WebSocket ws, byte[] audioData) {
        int seq = 1;
        int offset = FRAME_SIZE;

        while (offset < audioData.length) {
            int end = Math.min(offset + FRAME_SIZE, audioData.length);
            byte[] chunk = new byte[end - offset];
            System.arraycopy(audioData, offset, chunk, 0, chunk.length);

            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

                com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
                header.put("app_id", APP_ID);
                header.put("status", 1);

                com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
                audio.put("encoding", "raw");
                audio.put("sample_rate", 16000);
                audio.put("channels", 1);
                audio.put("bit_depth", 16);
                audio.put("status", 1);
                audio.put("seq", seq);
                audio.put("audio", Base64.getEncoder().encodeToString(chunk));

                com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
                payload.set("audio", audio);

                com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
                frame.set("header", header);
                frame.set("payload", payload);

                ws.sendText(mapper.writeValueAsString(frame), true);
            } catch (Exception e) {
                // ignore
            }

            offset = end;
            seq++;
            try { Thread.sleep(FRAME_INTERVAL_MS); } catch (InterruptedException ignored) {}
        }
    }

    private static void sendLastFrame(WebSocket ws) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", APP_ID);
            header.put("status", 2);

            com.fasterxml.jackson.databind.node.ObjectNode audio = mapper.createObjectNode();
            audio.put("encoding", "raw");
            audio.put("sample_rate", 16000);
            audio.put("channels", 1);
            audio.put("bit_depth", 16);
            audio.put("status", 2);
            audio.put("audio", "");

            com.fasterxml.jackson.databind.node.ObjectNode payload = mapper.createObjectNode();
            payload.set("audio", audio);

            com.fasterxml.jackson.databind.node.ObjectNode frame = mapper.createObjectNode();
            frame.set("header", header);
            frame.set("payload", payload);

            ws.sendText(mapper.writeValueAsString(frame), true);
        } catch (Exception e) {
            System.err.println("发送末帧失败: " + e.getMessage());
        }
    }

    private static byte[] extractPcmFromWav(File wavFile) throws IOException {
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

    private static class AudioEntry {
        String dirName;
        String variant;
        String sentenceTitle;
        File wavFile;

        AudioEntry(String dirName, String variant, String sentenceTitle, File wavFile) {
            this.dirName = dirName;
            this.variant = variant;
            this.sentenceTitle = sentenceTitle;
            this.wavFile = wavFile;
        }
    }
}
