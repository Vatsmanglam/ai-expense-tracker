package com.expenseai.tracker.service;

import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Lightweight Google Gemini REST API client supporting text and multimodal image requests.
 */
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String provider;
    private final String apiKey;
    private final String model;
    private final String baseUrl;

    public GeminiClient(
        ObjectMapper objectMapper,
        @Value("${app.ai.provider:gemini}") String provider,
        @Value("${app.ai.gemini.api-key:}") String apiKey,
        @Value("${app.ai.gemini.model:gemini-2.5-flash}") String model,
        @Value("${app.ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.objectMapper = objectMapper;
        this.provider = provider != null ? provider.trim() : "gemini";
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = model != null && !model.isBlank() ? model.trim() : "gemini-flash-latest";
        this.baseUrl = baseUrl != null ? baseUrl.replaceAll("/+$", "") : "https://generativelanguage.googleapis.com/v1beta";
    }

    public boolean isConfigured() {
        return "gemini".equalsIgnoreCase(provider)
            && !apiKey.isBlank()
            && !apiKey.startsWith("YOUR_");
    }

    public String getModel() {
        return model;
    }

    public String getProviderName() {
        return isConfigured() ? "gemini" : "fallback";
    }

    public Optional<String> generateText(String systemInstruction, String userPrompt, boolean expectJson) {
        return execute(systemInstruction, List.of(Map.of("text", userPrompt)), expectJson);
    }

    public Optional<String> generateWithImage(
        String systemInstruction,
        String userPrompt,
        byte[] imageBytes,
        String mimeType,
        boolean expectJson
    ) {
        String base64 = Base64.getEncoder().encodeToString(imageBytes);
        List<Map<String, Object>> parts = List.of(
            Map.of("text", userPrompt),
            Map.of("inline_data", Map.of("mime_type", mimeType, "data", base64))
        );
        return execute(systemInstruction, parts, expectJson);
    }

    private Optional<String> execute(String systemInstruction, List<Map<String, Object>> userParts, boolean expectJson) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            if (systemInstruction != null && !systemInstruction.isBlank()) {
                body.put("system_instruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
            }
            body.put("contents", List.of(Map.of("role", "user", "parts", userParts)));

            Map<String, Object> generationConfig = new LinkedHashMap<>();
            generationConfig.put("temperature", expectJson ? 0.1 : 0.4);
            if (expectJson) {
                generationConfig.put("responseMimeType", "application/json");
            }
            body.put("generationConfig", generationConfig);

            Set<String> modelsToTry = new LinkedHashSet<>();
            modelsToTry.add(model);
            modelsToTry.add("gemini-3.1-flash-lite-preview");
            modelsToTry.add("gemini-3-flash-preview");

            String rawResponse = null;
            for (String candidateModel : modelsToTry) {
                try {
                    String url = baseUrl + "/models/" + candidateModel + ":generateContent?key=" + apiKey;
                    rawResponse = restClient.post()
                        .uri(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(String.class);
                    if (rawResponse != null && !rawResponse.isBlank()) {
                        break;
                    }
                } catch (Exception ex) {
                    log.warn("Gemini model {} failed: {}", candidateModel, ex.getMessage());
                }
            }

            if (rawResponse == null || rawResponse.isBlank()) {
                return Optional.empty();
            }

            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                return Optional.empty();
            }
            JsonNode partsNode = candidates.get(0).path("content").path("parts");
            if (!partsNode.isArray() || partsNode.isEmpty()) {
                return Optional.empty();
            }
            String text = partsNode.get(0).path("text").asText("");
            if (text.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(expectJson ? stripCodeFences(text) : text.trim());
        } catch (Exception ex) {
            log.warn("Gemini API call failed, using fallback if available: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String stripCodeFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```[a-zA-Z]*\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }
}
