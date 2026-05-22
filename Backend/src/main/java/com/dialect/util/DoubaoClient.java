package com.dialect.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Slf4j
@Component
public class DoubaoClient {

    @Value("${doubao.api.key}")
    private String apiKey;

    @Value("${doubao.api.url}")
    private String apiUrl;

    @Value("${doubao.api.model}")
    private String model;

    @Value("${doubao.api.key2:}")
    private String apiKey2;

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    public SemanticResult analyzeSemantic(String recognizedText, String targetSentence, String dialectName) {
        return analyzeSemantic(recognizedText, targetSentence, dialectName, model);
    }

    public SemanticResult analyzeSemanticModel2(String recognizedText, String targetSentence, String dialectName) {
        if (apiKey2 == null || apiKey2.isEmpty()) {
            return analyzeSemantic(recognizedText, targetSentence, dialectName);
        }
        return analyzeSemanticWithKey(recognizedText, targetSentence, dialectName, apiKey2);
    }

    private SemanticResult analyzeSemantic(String recognizedText, String targetSentence, String dialectName, String useModel) {
        return analyzeSemanticInternal(recognizedText, targetSentence, dialectName, useModel, apiKey);
    }

    private SemanticResult analyzeSemanticWithKey(String recognizedText, String targetSentence, String dialectName, String useApiKey) {
        return analyzeSemanticInternal(recognizedText, targetSentence, dialectName, model, useApiKey);
    }

    private SemanticResult analyzeSemanticInternal(String recognizedText, String targetSentence, String dialectName, String useModel, String useApiKey) {
        try {
            String prompt = buildPrompt(recognizedText, targetSentence, dialectName);

            ObjectNode requestBody = mapper.createObjectNode();
            requestBody.put("model", useModel);
            requestBody.put("temperature", 0.3);
            requestBody.put("max_tokens", 500);

            ArrayNode messages = requestBody.putArray("messages");
            ObjectNode systemMsg = messages.addObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", "你是一个方言评测专家。请严格按照JSON格式回复，不要包含任何其他文字。");

            ObjectNode userMsg = messages.addObject();
            userMsg.put("role", "user");
            userMsg.put("content", prompt);

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + useApiKey)
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(requestBody)))
                .timeout(Duration.ofSeconds(30))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.error("Doubao API call failed (model={}): status={}, body={}", useModel, response.statusCode(), response.body());
                return new SemanticResult(50, "语义分析暂时不可用", false);
            }

            JsonNode responseNode = mapper.readTree(response.body());
            String content = responseNode.path("choices").path(0).path("message").path("content").asText("");

            log.info("Doubao raw response (model={}): {}", useModel, content);

            return parseResponse(content);

        } catch (Exception e) {
            log.error("Doubao semantic analysis failed (model={}): {}", useModel, e.getMessage());
            return new SemanticResult(50, "语义分析暂时不可用", false);
        }
    }

    private String buildPrompt(String recognizedText, String targetSentence, String dialectName) {
        return String.format(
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
            "}\n\n" +
            "评分标准：\n" +
            "- 完全一致：90-100分\n" +
            "- 语义相同但用词不同：70-89分\n" +
            "- 部分匹配：40-69分\n" +
            "- 完全不匹配：0-39分\n" +
            "- 使用了方言特色用词（如\"中\"=\"好\"、\"馍\"=\"馒头\"、\"咋\"=\"怎么\"等）额外加分",
            targetSentence, recognizedText, dialectName
        );
    }

    private SemanticResult parseResponse(String content) {
        try {
            String jsonStr = content.trim();
            if (jsonStr.startsWith("```json")) {
                jsonStr = jsonStr.substring(7);
            }
            if (jsonStr.startsWith("```")) {
                jsonStr = jsonStr.substring(3);
            }
            if (jsonStr.endsWith("```")) {
                jsonStr = jsonStr.substring(0, jsonStr.length() - 3);
            }
            jsonStr = jsonStr.trim();

            JsonNode node = mapper.readTree(jsonStr);
            int score = node.path("score").asInt(50);
            String feedback = node.path("feedback").asText("语义分析完成");
            boolean isDialectWord = node.path("is_dialect_word").asBoolean(false);
            String dialectWords = node.path("dialect_words").asText("");

            if (isDialectWord && !dialectWords.isEmpty()) {
                feedback += "（方言用词：" + dialectWords + "）";
            }

            return new SemanticResult(score, feedback, isDialectWord);
        } catch (Exception e) {
            log.warn("解析豆包回复失败，使用默认结果: {}", e.getMessage());
            return new SemanticResult(50, content, false);
        }
    }

    public static class SemanticResult {
        public final int score;
        public final String feedback;
        public final boolean isDialectWord;

        public SemanticResult(int score, String feedback, boolean isDialectWord) {
            this.score = Math.max(0, Math.min(100, score));
            this.feedback = feedback;
            this.isDialectWord = isDialectWord;
        }
    }
}
