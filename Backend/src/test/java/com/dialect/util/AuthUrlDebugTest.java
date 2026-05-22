package com.dialect.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class AuthUrlDebugTest {

    private static final String API_SECRET = "YTMzZTFkOGFkZGNlOWYyMDViNDg2OTRk";
    private static final String API_KEY = "4b4ebb4f7172797c4b51e1f37f77ed47";
    private static final String WS_URL = "wss://iat.cn-huabei-1.xf-yun.com/v1";

    @Test
    public void debugAuthUrl() throws Exception {
        URI uri = new URI(WS_URL);
        String host = uri.getHost();
        String path = uri.getRawPath();

        System.out.println("=== URL解析 ===");
        System.out.println("host: " + host);
        System.out.println("path: " + path);

        long timestamp = System.currentTimeMillis() / 1000;

        String date1 = java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME
            .format(java.time.ZonedDateTime.ofInstant(
                java.time.Instant.ofEpochSecond(timestamp),
                java.time.ZoneId.of("GMT")));
        System.out.println("\n=== DateTimeFormatter.RFC_1123_DATE_TIME ===");
        System.out.println("date: [" + date1 + "]");

        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
        String date2 = sdf.format(new Date(timestamp * 1000));
        System.out.println("\n=== SimpleDateFormat ===");
        System.out.println("date: [" + date2 + "]");

        System.out.println("\n=== 两种格式是否一致 ===");
        System.out.println("一致: " + date1.equals(date2));
        if (!date1.equals(date2)) {
            System.out.println("差异:");
            for (int i = 0; i < Math.max(date1.length(), date2.length()); i++) {
                char c1 = i < date1.length() ? date1.charAt(i) : '?';
                char c2 = i < date2.length() ? date2.charAt(i) : '?';
                if (c1 != c2) {
                    System.out.println("  位置" + i + ": DateTimeFormatter='" + c1 + "' (0x" + (int)c1 + ") vs SimpleDateFormat='" + c2 + "' (0x" + (int)c2 + ")");
                }
            }
        }

        String signatureOrigin = "host: " + host + "\n" +
            "date: " + date2 + "\n" +
            "GET " + path + " HTTP/1.1";

        System.out.println("\n=== signature_origin ===");
        System.out.println(signatureOrigin.replace("\n", "\\n"));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(API_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = Base64.getEncoder().encodeToString(
            mac.doFinal(signatureOrigin.getBytes(StandardCharsets.UTF_8)));

        System.out.println("\n=== signature ===");
        System.out.println(signature);

        String authorization = String.format(
            "api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"",
            API_KEY, "hmac-sha256", "host date request-line", signature);

        System.out.println("\n=== authorization_origin ===");
        System.out.println(authorization);

        String authorizationBase64 = Base64.getEncoder().encodeToString(
            authorization.getBytes(StandardCharsets.UTF_8));

        String authUrl = WS_URL + "?authorization=" + URLEncoder.encode(authorizationBase64, "UTF-8")
            + "&date=" + URLEncoder.encode(date2, "UTF-8")
            + "&host=" + URLEncoder.encode(host, "UTF-8");

        System.out.println("\n=== 测试WebSocket连接(SimpleDateFormat) ===");
        testWebSocket(authUrl);

        System.out.println("\n\n=== 测试WebSocket连接(DateTimeFormatter) ===");
        String signatureOrigin2 = "host: " + host + "\n" +
            "date: " + date1 + "\n" +
            "GET " + path + " HTTP/1.1";
        Mac mac2 = Mac.getInstance("HmacSHA256");
        mac2.init(new SecretKeySpec(API_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature2 = Base64.getEncoder().encodeToString(
            mac2.doFinal(signatureOrigin2.getBytes(StandardCharsets.UTF_8)));
        String authorization2 = String.format(
            "api_key=\"%s\", algorithm=\"%s\", headers=\"%s\", signature=\"%s\"",
            API_KEY, "hmac-sha256", "host date request-line", signature2);
        String authorizationBase64_2 = Base64.getEncoder().encodeToString(
            authorization2.getBytes(StandardCharsets.UTF_8));
        String authUrl2 = WS_URL + "?authorization=" + URLEncoder.encode(authorizationBase64_2, "UTF-8")
            + "&date=" + URLEncoder.encode(date1, "UTF-8")
            + "&host=" + URLEncoder.encode(host, "UTF-8");
        testWebSocket(authUrl2);
    }

    private void testWebSocket(String authUrl) throws Exception {
        try {
            java.net.http.HttpClient client = java.net.http.HttpClient.newBuilder()
                .version(java.net.http.HttpClient.Version.HTTP_1_1)
                .connectTimeout(java.time.Duration.ofSeconds(10))
                .build();

            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.atomic.AtomicReference<String> error = new java.util.concurrent.atomic.AtomicReference<>("");

            java.net.http.WebSocket ws = client.newWebSocketBuilder()
                .buildAsync(URI.create(authUrl), new java.net.http.WebSocket.Listener() {
                    StringBuilder buf = new StringBuilder();
                    @Override
                    public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket webSocket, CharSequence data, boolean last) {
                        buf.append(data);
                        if (last) {
                            System.out.println("收到消息: " + buf);
                            buf.setLength(0);
                        }
                        webSocket.request(1);
                        return null;
                    }
                    @Override
                    public java.util.concurrent.CompletionStage<?> onClose(java.net.http.WebSocket webSocket, int statusCode, String reason) {
                        System.out.println("连接关闭: " + statusCode + " " + reason);
                        latch.countDown();
                        return null;
                    }
                    @Override
                    public void onError(java.net.http.WebSocket webSocket, Throwable err) {
                        System.out.println("连接错误: " + err.getMessage());
                        error.set(err.getMessage());
                        latch.countDown();
                    }
                }).get(10, java.util.concurrent.TimeUnit.SECONDS);

            System.out.println("✅ WebSocket连接成功！等待响应...");
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
            ws.sendClose(java.net.http.WebSocket.NORMAL_CLOSURE, "done");
        } catch (Exception e) {
            System.out.println("❌ WebSocket连接失败: " + e.getMessage());
            if (e.getCause() != null) {
                System.out.println("   原因: " + e.getCause().getMessage());
            }
        }
    }
}
