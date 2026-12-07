package com.vudinh.careerai.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Bound from environment variables via application.properties; see .env.example. */
@ConfigurationProperties("careerai.llm")
public record LlmProperties(
        String apiKey,
        String model,
        String baseUrl,
        Duration connectTimeout,
        Duration readTimeout,
        int maxRetries,
        Duration maxBackoff,
        int maxTokens,
        String effort) {

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
