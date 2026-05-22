package com.dialect.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
public class XunfeiIatClient {

    @Value("${xunfei.iat.app-id}")
    private String appId;

    @Value("${xunfei.iat.api-secret}")
    private String apiSecret;

    @Value("${xunfei.iat.api-key}")
    private String apiKey;

    @Value("${xunfei.iat.ws-url}")
    private String wsUrl;

    @Value("${xunfei.iat2.app-id:}")
    private String appId2;

    @Value("${xunfei.iat2.api-secret:}")
    private String apiSecret2;

    @Value("${xunfei.iat2.api-key:}")
    private String apiKey2;

    @Value("${xunfei.iat2.ws-url:}")
    private String wsUrl2;

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final int FRAME_SIZE = 1280;
    private static final int FRAME_INTERVAL_MS = 40;
    private static final int MAX_RETRIES = 2;

    private final AtomicInteger accountCounter = new AtomicInteger(0);

    private volatile java.net.http.HttpClient sharedClient;

    private java.net.http.HttpClient getHttpClient() {
        if (sharedClient == null) {
            synchronized (this) {
                if (sharedClient == null) {
                    sharedClient = java.net.http.HttpClient.newBuilder()
                        .version(java.net.http.HttpClient.Version.HTTP_1_1)
                        .connectTimeout(java.time.Duration.ofSeconds(5))
                        .build();
                }
            }
        }
        return sharedClient;
    }

    private boolean hasSecondAccount() {
        return appId2 != null && !appId2.isEmpty()
            && apiSecret2 != null && !apiSecret2.isEmpty()
            && apiKey2 != null && !apiKey2.isEmpty();
    }

    private int selectAccount() {
        if (!hasSecondAccount()) return 0;
        return accountCounter.getAndIncrement() % 2;
    }

    public String recognize(byte[] audioData) {
        int account = selectAccount();
        String useAppId = account == 0 ? appId : appId2;
        String useApiSecret = account == 0 ? apiSecret : apiSecret2;
        String useApiKey = account == 0 ? apiKey : apiKey2;
        String useWsUrl = account == 0 ? wsUrl : wsUrl2;

        log.info("Xunfei recognize using account {} (appId={})", account, useAppId.substring(0, 4) + "***");

        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                return doRecognize(audioData, useAppId, useApiSecret, useApiKey, useWsUrl);
            } catch (java.net.ConnectException e) {
                log.warn("Xunfei WebSocket connect failed (account {}, attempt {}): {}", account, attempt + 1, e.getMessage());
                if (attempt < MAX_RETRIES) {
                    try { Thread.sleep(500 * (attempt + 1)); } catch (InterruptedException ignored) {}
                    sharedClient = null;
                }
            } catch (Exception e) {
                log.error("Xunfei recognize failed (account {}): {}", account, e.getMessage());
                if (hasSecondAccount() && account == 0) {
                    log.info("Fallback to account 1");
                    try {
                        return doRecognize(audioData, appId2, apiSecret2, apiKey2, wsUrl2);
                    } catch (Exception ex) {
                        log.error("Xunfei fallback account 1 also failed: {}", ex.getMessage());
                        return "";
                    }
                }
                return "";
            }
        }

        if (hasSecondAccount() && account == 0) {
            log.info("All retries exhausted on account 0, trying account 1");
            try {
                return doRecognize(audioData, appId2, apiSecret2, apiKey2, wsUrl2);
            } catch (Exception ex) {
                log.error("Xunfei account 1 also failed: {}", ex.getMessage());
            }
        }
        return "";
    }

    private String doRecognize(byte[] audioData, String useAppId, String useApiSecret, String useApiKey, String useWsUrl) throws Exception {
        java.net.http.WebSocket ws = null;
        try {
            String authUrl = buildAuthUrl(useApiSecret, useApiKey, useWsUrl);
            log.info("Xunfei auth URL built, audio size: {} bytes, account: {}", audioData.length, useAppId.substring(0, 4) + "***");

            TreeMap<Integer, String> sentenceMap = new TreeMap<>();
            CountDownLatch latch = new CountDownLatch(1);
            AtomicReference<Integer> errorCode = new AtomicReference<>(null);

            ws = getHttpClient().newWebSocketBuilder()
                .buildAsync(URI.create(authUrl), new java.net.http.WebSocket.Listener() {
                    StringBuilder messageBuffer = new StringBuilder();

                    @Override
                    public void onOpen(java.net.http.WebSocket webSocket) {
                        sendFirstFrame(webSocket, audioData, useAppId);
                        sendAudioFrames(webSocket, audioData, useAppId);
                        sendLastFrame(webSocket, useAppId);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(java.net.http.WebSocket webSocket, CharSequence data, boolean last) {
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
                                    log.error("Xunfei error: code={}, message={}, sid={}, account={}", code, message, sid, useAppId.substring(0, 4) + "***");
                                    errorCode.set(code);
                                    latch.countDown();
                                    webSocket.request(1);
                                    return null;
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
                            log.error("Parse Xunfei response failed: {}", e.getMessage());
                        }

                        webSocket.request(1);
                        return null;
                    }

                    @Override
                    public CompletionStage<?> onClose(java.net.http.WebSocket webSocket, int statusCode, String reason) {
                        latch.countDown();
                        return null;
                    }

                    @Override
                    public void onError(java.net.http.WebSocket webSocket, Throwable error) {
                        log.error("Xunfei WebSocket error: {}", error.getMessage());
                        latch.countDown();
                    }
                }).get(10, TimeUnit.SECONDS);

            boolean completed = latch.await(30, TimeUnit.SECONDS);
            if (!completed) {
                log.warn("Xunfei recognize timeout, closing WebSocket");
                try { ws.sendClose(1000, "client timeout"); } catch (Exception ignored) {}
            }

            if (errorCode.get() != null) {
                log.error("Xunfei returned error code: {}", errorCode.get());
                return "";
            }

            StringBuilder finalText = new StringBuilder();
            for (Map.Entry<Integer, String> entry : sentenceMap.entrySet()) {
                finalText.append(entry.getValue());
            }

            String recognized = finalText.toString().trim();
            log.info("Xunfei final result: {}", recognized);
            return recognized;

        } catch (Exception e) {
            if (ws != null) {
                try { ws.sendClose(1000, "client error"); } catch (Exception ignored) {}
            }
            throw e;
        }
    }

    private void sendFirstFrame(java.net.http.WebSocket ws, byte[] audioData, String useAppId) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", useAppId);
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
            log.error("Send first frame failed: {}", e.getMessage());
        }
    }

    private void sendAudioFrames(java.net.http.WebSocket ws, byte[] audioData, String useAppId) {
        int seq = 1;
        int offset = FRAME_SIZE;

        while (offset < audioData.length) {
            int end = Math.min(offset + FRAME_SIZE, audioData.length);
            byte[] chunk = new byte[end - offset];
            System.arraycopy(audioData, offset, chunk, 0, chunk.length);

            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

                com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
                header.put("app_id", useAppId);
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
                log.error("Send audio frame failed: seq={}", seq);
            }

            offset = end;
            seq++;
            try { Thread.sleep(FRAME_INTERVAL_MS); } catch (InterruptedException ignored) {}
        }
    }

    private void sendLastFrame(java.net.http.WebSocket ws, String useAppId) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();

            com.fasterxml.jackson.databind.node.ObjectNode header = mapper.createObjectNode();
            header.put("app_id", useAppId);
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
            log.error("Send last frame failed: {}", e.getMessage());
        }
    }

    private String buildAuthUrl(String useApiSecret, String useApiKey, String useWsUrl) throws Exception {
        URI uri = new URI(useWsUrl);
        String host = uri.getHost();
        String path = uri.getRawPath();

        long timestamp = System.currentTimeMillis() / 1000;
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", java.util.Locale.US);
        sdf.setTimeZone(java.util.TimeZone.getTimeZone("GMT"));
        String date = sdf.format(new java.util.Date(timestamp * 1000));

        String signatureOrigin = "host: " + host + "\n" +
            "date: " + date + "\n" +
            "GET " + path + " HTTP/1.1";

        Mac mac = Mac.getInstance(HMAC_SHA256);
        mac.init(new SecretKeySpec(useApiSecret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
        String signature = Base64.getEncoder().encodeToString(
            mac.doFinal(signatureOrigin.getBytes(StandardCharsets.UTF_8)));

        String authorization = String.format(
            "api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"",
            useApiKey, "hmac-sha256", "host date request-line", signature);

        String authorizationBase64 = Base64.getEncoder().encodeToString(
            authorization.getBytes(StandardCharsets.UTF_8));

        return useWsUrl + "?authorization=" + URLEncoder.encode(authorizationBase64, "UTF-8")
            + "&date=" + URLEncoder.encode(date, "UTF-8")
            + "&host=" + URLEncoder.encode(host, "UTF-8");
    }
}
