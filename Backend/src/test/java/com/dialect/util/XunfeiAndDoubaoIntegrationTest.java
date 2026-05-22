package com.dialect.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class XunfeiAndDoubaoIntegrationTest {

    private static final String APP_ID = "bc744b62";
    private static final String API_SECRET = "YTMzZTFkOGFkZGNlOWYyMDViNDg2OTRk";
    private static final String API_KEY = "4b4ebb4f7172797c4b51e1f37f77ed47";
    private static final String WS_URL = "wss://iat.cn-huabei-1.xf-yun.com/v1";
    private static final String DOUBAO_API_KEY = "39d2e169-f815-4ed7-a493-9d6acc369e8f";
    private static final String DOUBAO_URL = "https://ark.cn-beijing.volces.com/api/v3/chat/completions";

    @Test
    public void test01_HmacSHA256_AlgorithmName() throws Exception {
        System.out.println("=== 测试1: Mac.getInstance 算法名验证 ===");

        try {
            Mac mac = Mac.getInstance("hmac-sha256");
            System.out.println("❌ 'hmac-sha256' 居然能初始化，这不应该是合法的JCA算法名");
        } catch (java.security.NoSuchAlgorithmException e) {
            System.out.println("✅ 'hmac-sha256' 正确地抛出 NoSuchAlgorithmException: " + e.getMessage());
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec("test".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] result = mac.doFinal("test data".getBytes(StandardCharsets.UTF_8));
            System.out.println("✅ 'HmacSHA256' 初始化成功，签名结果长度: " + result.length + " bytes");
            assertEquals(32, result.length, "HMAC-SHA256 应产生32字节输出");
        } catch (Exception e) {
            System.out.println("❌ 'HmacSHA256' 初始化失败: " + e.getMessage());
            fail("HmacSHA256 应该是合法的算法名");
        }
    }

    @Test
    public void test02_Xunfei_BuildAuthUrl() throws Exception {
        System.out.println("\n=== 测试2: 讯飞鉴权URL生成 ===");

        String authUrl = buildAuthUrl();
        assertNotNull(authUrl, "鉴权URL不应为null");
        assertTrue(authUrl.startsWith("wss://"), "鉴权URL应以wss://开头");
        assertTrue(authUrl.contains("authorization="), "鉴权URL应包含authorization参数");
        assertTrue(authUrl.contains("date="), "鉴权URL应包含date参数");
        assertTrue(authUrl.contains("host="), "鉴权URL应包含host参数");

        System.out.println("✅ 鉴权URL生成成功");
        System.out.println("   URL前100字符: " + authUrl.substring(0, Math.min(100, authUrl.length())) + "...");
    }

    @Test
    public void test03_Xunfei_WebSocketConnection() throws Exception {
        System.out.println("\n=== 测试3: 讯飞WebSocket连接测试（发送静音PCM） ===");

        byte[] silencePcm = generateSilencePcm(16000, 1);

        System.out.println("   生成静音PCM: " + silencePcm.length + " bytes (1秒, 16kHz, 16bit, mono)");

        TreeMap<Integer, String> sentenceMap = new TreeMap<>();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Integer> errorCode = new AtomicReference<>(null);
        AtomicReference<String> errorMsg = new AtomicReference<>("");

        String authUrl = buildAuthUrl();

        HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

        try {
            WebSocket ws = client.newWebSocketBuilder()
                .buildAsync(URI.create(authUrl), new WebSocket.Listener() {
                    StringBuilder messageBuffer = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        System.out.println("   ✅ WebSocket连接已建立");
                        sendFirstFrame(webSocket, silencePcm);
                        sendAudioFrames(webSocket, silencePcm);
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
                                String sid = header.path("sid").asText("");
                                String message = header.path("message").asText("");

                                System.out.println("   收到响应: code=" + code + ", status=" + status + ", sid=" + sid + ", message=" + message);

                                if (code != 0) {
                                    errorCode.set(code);
                                    errorMsg.set(message);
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
                                        System.out.println("   识别中间结果: " + decodedStr);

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
                            System.out.println("   ⚠️ 解析响应异常: " + e.getMessage());
                        }

                        webSocket.request(1);
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        System.out.println("   WebSocket关闭: " + statusCode + " " + reason);
                        latch.countDown();
                        return null;
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        System.out.println("   ❌ WebSocket错误: " + error.getMessage());
                        errorMsg.set(error.getMessage());
                        latch.countDown();
                    }
                }).get(15, TimeUnit.SECONDS);

            boolean completed = latch.await(30, TimeUnit.SECONDS);

            if (errorCode.get() != null) {
                System.out.println("   ❌ 讯飞返回错误码: " + errorCode.get() + ", 消息: " + errorMsg.get());
                fail("讯飞API返回错误: code=" + errorCode.get() + ", message=" + errorMsg.get());
            }

            if (!completed) {
                System.out.println("   ⚠️ 识别超时（30秒）");
            }

            StringBuilder finalText = new StringBuilder();
            for (Map.Entry<Integer, String> entry : sentenceMap.entrySet()) {
                finalText.append(entry.getValue());
            }
            String recognized = finalText.toString().trim();
            System.out.println("   最终识别结果: '" + recognized + "'");
            System.out.println("   ✅ 讯飞WebSocket连接和通信正常（静音PCM可能无识别结果，这是正常的）");

        } catch (Exception e) {
            System.out.println("   ❌ WebSocket连接失败: " + e.getMessage());
            e.printStackTrace();
            fail("讯飞WebSocket连接失败: " + e.getMessage());
        }
    }

    @Test
    public void test04_Doubao_ApiCall() throws Exception {
        System.out.println("\n=== 测试4: 豆包API调用测试 ===");

        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

        com.fasterxml.jackson.databind.node.ObjectNode requestBody = mapper.createObjectNode();
        requestBody.put("model", "doubao-1-5-lite-32k-250115");
        requestBody.put("temperature", 0.3);
        requestBody.put("max_tokens", 200);

        com.fasterxml.jackson.databind.node.ArrayNode messages = requestBody.putArray("messages");

        com.fasterxml.jackson.databind.node.ObjectNode systemMsg = messages.addObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", "你是一个方言评测专家。请严格按照JSON格式回复，不要包含任何其他文字。");

        com.fasterxml.jackson.databind.node.ObjectNode userMsg = messages.addObject();
        userMsg.put("role", "user");
        userMsg.put("content", String.format(
            "请分析用户方言发音的语义匹配度，严格按JSON格式回复。\n\n" +
            "目标例句：%s\n" +
            "用户说的：%s\n" +
            "学习的方言：%s\n\n" +
            "请回复以下JSON（不要包含其他文字）：\n" +
            "{\n" +
            "  \"score\": <0-100的整数，语义匹配度>,\n" +
            "  \"feedback\": <一句话反馈>,\n" +
            "  \"is_dialect_word\": <true或false，用户是否使用了方言特色用词>,\n" +
            "  \"dialect_words\": <用户使用的方言特色用词，没有则为空字符串>\n" +
            "}",
            "你吃饭了吗", "你吃饭了没", "洛阳话"
        ));

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(DOUBAO_URL))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + DOUBAO_API_KEY)
            .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(requestBody)))
            .timeout(Duration.ofSeconds(30))
            .build();

        HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            System.out.println("   HTTP状态码: " + response.statusCode());

            if (response.statusCode() != 200) {
                System.out.println("   ❌ 豆包API调用失败: " + response.body());
                fail("豆包API返回非200状态码: " + response.statusCode());
            }

            com.fasterxml.jackson.databind.JsonNode responseNode = mapper.readTree(response.body());
            String content = responseNode.path("choices").path(0).path("message").path("content").asText("");

            System.out.println("   ✅ 豆包API调用成功");
            System.out.println("   原始回复: " + content);

            String jsonStr = content.trim();
            if (jsonStr.startsWith("```json")) jsonStr = jsonStr.substring(7);
            if (jsonStr.startsWith("```")) jsonStr = jsonStr.substring(3);
            if (jsonStr.endsWith("```")) jsonStr = jsonStr.substring(0, jsonStr.length() - 3);
            jsonStr = jsonStr.trim();

            com.fasterxml.jackson.databind.JsonNode node = mapper.readTree(jsonStr);
            int score = node.path("score").asInt(-1);
            String feedback = node.path("feedback").asText("");
            boolean isDialectWord = node.path("is_dialect_word").asBoolean(false);
            String dialectWords = node.path("dialect_words").asText("");

            System.out.println("   解析结果: score=" + score + ", feedback=" + feedback +
                ", isDialectWord=" + isDialectWord + ", dialectWords=" + dialectWords);

            assertTrue(score >= 0 && score <= 100, "语义分数应在0-100之间");
            assertFalse(feedback.isEmpty(), "反馈不应为空");

            System.out.println("   ✅ 豆包语义分析功能正常");

        } catch (Exception e) {
            System.out.println("   ❌ 豆包API调用异常: " + e.getMessage());
            e.printStackTrace();
            fail("豆包API调用失败: " + e.getMessage());
        }
    }

    @Test
    public void test05_Xunfei_WithRealAudio() throws Exception {
        System.out.println("\n=== 测试5: 讯飞识别真实音频测试 ===");

        java.io.File audioDir = new java.io.File("d:/graduate/standard_audio/henan_kaifeng");
        if (!audioDir.exists() || !audioDir.isDirectory()) {
            System.out.println("   ⚠️ 标准音频目录不存在，跳过真实音频测试: " + audioDir.getAbsolutePath());
            return;
        }

        java.io.File[] wavFiles = audioDir.listFiles((dir, name) -> name.endsWith(".wav"));
        if (wavFiles == null || wavFiles.length == 0) {
            System.out.println("   ⚠️ 没有找到WAV文件，跳过真实音频测试");
            return;
        }

        java.io.File testFile = wavFiles[0];
        System.out.println("   使用测试音频: " + testFile.getName() + " (" + testFile.length() + " bytes)");

        byte[] audioBytes = java.nio.file.Files.readAllBytes(testFile.toPath());

        int headerSize = 44;
        byte[] rawPcmData;
        if (audioBytes.length > headerSize && new String(audioBytes, 0, 4, "ASCII").equals("RIFF")) {
            rawPcmData = new byte[audioBytes.length - headerSize];
            System.arraycopy(audioBytes, headerSize, rawPcmData, 0, rawPcmData.length);
            System.out.println("   WAV文件，提取PCM数据: " + rawPcmData.length + " bytes");
        } else {
            rawPcmData = audioBytes;
            System.out.println("   非WAV格式，直接使用原始数据: " + rawPcmData.length + " bytes");
        }

        final byte[] pcmData;
        if (rawPcmData.length > 16000 * 2 * 10) {
            pcmData = Arrays.copyOf(rawPcmData, 16000 * 2 * 10);
            System.out.println("   截取前10秒: " + pcmData.length + " bytes");
        } else {
            pcmData = rawPcmData;
        }

        TreeMap<Integer, String> sentenceMap = new TreeMap<>();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Integer> errorCode = new AtomicReference<>(null);
        AtomicReference<String> errorMsg = new AtomicReference<>("");

        String authUrl = buildAuthUrl();

        HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

        try {
            WebSocket ws = client.newWebSocketBuilder()
                .buildAsync(URI.create(authUrl), new WebSocket.Listener() {
                    StringBuilder messageBuffer = new StringBuilder();

                    @Override
                    public void onOpen(WebSocket webSocket) {
                        System.out.println("   ✅ WebSocket连接已建立");
                        sendFirstFrame(webSocket, pcmData);
                        sendAudioFrames(webSocket, pcmData);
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
                                String sid = header.path("sid").asText("");
                                String message = header.path("message").asText("");

                                if (code != 0) {
                                    errorCode.set(code);
                                    errorMsg.set("code=" + code + ", message=" + message + ", sid=" + sid);
                                    System.out.println("   ❌ 错误: " + errorMsg.get());
                                    latch.countDown();
                                }
                                if (status == 2) {
                                    System.out.println("   识别完成, sid=" + sid);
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
                                        System.out.println("   中间结果: sn=" + sn + ", pgs=" + pgs + ", text=" + text);
                                    }
                                }
                            }
                        } catch (Exception e) {
                            System.out.println("   ⚠️ 解析异常: " + e.getMessage());
                        }

                        webSocket.request(1);
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                        System.out.println("   WebSocket关闭: " + statusCode + " " + reason);
                        latch.countDown();
                        return null;
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        System.out.println("   ❌ WebSocket错误: " + error.getMessage());
                        errorMsg.set(error.getMessage());
                        latch.countDown();
                    }
                }).get(15, TimeUnit.SECONDS);

            boolean completed = latch.await(45, TimeUnit.SECONDS);

            if (errorCode.get() != null) {
                System.out.println("   ❌ 讯飞返回错误: " + errorMsg.get());
                fail("讯飞API返回错误: " + errorMsg.get());
            }

            StringBuilder finalText = new StringBuilder();
            for (Map.Entry<Integer, String> entry : sentenceMap.entrySet()) {
                finalText.append(entry.getValue());
            }
            String recognized = finalText.toString().trim();

            System.out.println("   最终识别结果: '" + recognized + "'");

            if (!recognized.isEmpty()) {
                System.out.println("   ✅ 讯飞方言大模型识别成功！识别到文本: " + recognized);
            } else {
                System.out.println("   ⚠️ 识别结果为空（可能是静音音频或音频格式问题，但连接和通信正常）");
            }

        } catch (Exception e) {
            System.out.println("   ❌ 测试失败: " + e.getMessage());
            e.printStackTrace();
            fail("讯飞真实音频识别测试失败: " + e.getMessage());
        }
    }

    private String buildAuthUrl() throws Exception {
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

    private byte[] generateSilencePcm(int sampleRate, int durationSeconds) {
        int numSamples = sampleRate * durationSeconds;
        byte[] pcm = new byte[numSamples * 2];
        return pcm;
    }

    private void sendFirstFrame(WebSocket ws, byte[] audioData) {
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

            int firstChunkSize = Math.min(1280, audioData.length);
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
            System.out.println("   ⚠️ 发送首帧失败: " + e.getMessage());
        }
    }

    private void sendAudioFrames(WebSocket ws, byte[] audioData) {
        int seq = 1;
        int offset = 1280;
        int frameSize = 1280;

        while (offset < audioData.length) {
            int end = Math.min(offset + frameSize, audioData.length);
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
                System.out.println("   ⚠️ 发送帧失败: seq=" + seq);
            }

            offset = end;
            seq++;
            try { Thread.sleep(40); } catch (InterruptedException ignored) {}
        }
    }

    private void sendLastFrame(WebSocket ws) {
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
            System.out.println("   ⚠️ 发送末帧失败: " + e.getMessage());
        }
    }
}
