package com.researchdiscovery.client;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Objects;

// Uses Groq's free-tier API (OpenAI-compatible). Get a key at console.groq.com
@Component
@RequiredArgsConstructor
@Slf4j
public class AnthropicClient {

    private final RestTemplate restTemplate;

    @Value("${app.groq-api-key:}")
    private String apiKey;

    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String MODEL   = "llama-3.3-70b-versatile";

    public String complete(String systemPrompt, String userMessage) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("[AnthropicClient] GROQ_API_KEY not configured — reading path will use fallback");
            return null;
        }
        try {
            var headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + apiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            var body = Map.of(
                "model",    MODEL,
                "messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user",   "content", userMessage)
                )
            );

            var entity   = new HttpEntity<>(body, headers);
            var response = restTemplate.exchange(API_URL, HttpMethod.POST, entity, GroqResponse.class);
            String result = Objects.requireNonNull(response.getBody())
                .choices().get(0).message().get("content").toString();
            log.debug("[AnthropicClient] Groq response length: {} chars", result.length());
            return result;
        } catch (RestClientException e) {
            log.error("[AnthropicClient] Groq API call failed: {}", e.getMessage());
            throw new RuntimeException("LLM API unavailable: " + e.getMessage(), e);
        }
    }

    public record GroqResponse(List<Choice> choices) {}
    public record Choice(Map<String, Object> message) {}
}
