package com.vudinh.careerai.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Direct REST call to the Anthropic Messages API with JSON-schema structured output.
 * Bounded: per-request connect/read timeouts and at most {@code maxRetries} retries on
 * retryable failures (timeout, 429, 5xx, network), with a capped backoff.
 */
public class AnthropicClient {

    private static final Logger log = LoggerFactory.getLogger(AnthropicClient.class);
    private static final String API_VERSION = "2023-06-01";

    public record Completion(String text, String model, long inputTokens, long outputTokens) {
    }

    private final RestClient restClient;
    private final LlmProperties props;
    private final ObjectMapper mapper;

    public AnthropicClient(RestClient restClient, LlmProperties props, ObjectMapper mapper) {
        this.restClient = restClient;
        this.props = props;
        this.mapper = mapper;
    }

    public Completion complete(String system, String userMessage, Map<String, Object> jsonSchema) {
        if (!props.configured()) {
            throw new LlmException(LlmException.Kind.NOT_CONFIGURED, "ANTHROPIC_API_KEY is not set");
        }
        Map<String, Object> body = Map.of(
                "model", props.model(),
                "max_tokens", props.maxTokens(),
                "system", system,
                "messages", List.of(Map.of("role", "user", "content", userMessage)),
                "output_config", Map.of(
                        "effort", props.effort(),
                        "format", Map.of("type", "json_schema", "schema", jsonSchema)));

        LlmException last = null;
        for (int attempt = 0; attempt <= props.maxRetries(); attempt++) {
            try {
                return parse(send(body));
            } catch (RetryableWithDelay e) {
                last = e.failure;
                if (attempt < props.maxRetries()) {
                    log.warn("LLM call failed ({}), retry {}/{}", last.kind(), attempt + 1, props.maxRetries());
                    sleep(e.delay);
                }
            }
        }
        throw last;
    }

    private String send(Map<String, Object> body) {
        try {
            ResponseEntity<String> response = restClient.post()
                    .uri(props.baseUrl() + "/v1/messages")
                    .header("x-api-key", props.apiKey())
                    .header("anthropic-version", API_VERSION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(String.class);
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            int status = e.getStatusCode().value();
            if (status == 429 || status == 529 || status >= 500) {
                LlmException.Kind kind = status == 429 ? LlmException.Kind.RATE_LIMITED : LlmException.Kind.SERVER_ERROR;
                throw new RetryableWithDelay(new LlmException(kind, "HTTP " + status), retryAfter(e.getResponseHeaders()));
            }
            throw new LlmException(LlmException.Kind.CLIENT_ERROR, "HTTP " + status);
        } catch (ResourceAccessException e) {
            boolean timeout = e.getCause() instanceof SocketTimeoutException || e.getCause() instanceof HttpTimeoutException;
            LlmException.Kind kind = timeout ? LlmException.Kind.TIMEOUT : LlmException.Kind.NETWORK;
            throw new RetryableWithDelay(new LlmException(kind, kind.name().toLowerCase()), Duration.ofMillis(250));
        }
    }

    private Completion parse(String raw) {
        try {
            JsonNode root = mapper.readTree(raw);
            String stopReason = root.path("stop_reason").asText();
            if ("refusal".equals(stopReason)) {
                throw new LlmException(LlmException.Kind.REFUSED, "model refused");
            }
            if ("max_tokens".equals(stopReason)) {
                throw new LlmException(LlmException.Kind.MALFORMED_RESPONSE, "output truncated at max_tokens");
            }
            for (JsonNode block : root.path("content")) {
                if ("text".equals(block.path("type").asText())) {
                    JsonNode usage = root.path("usage");
                    return new Completion(block.path("text").asText(), root.path("model").asText(),
                            usage.path("input_tokens").asLong(), usage.path("output_tokens").asLong());
                }
            }
            throw new LlmException(LlmException.Kind.MALFORMED_RESPONSE, "no text block in response");
        } catch (LlmException e) {
            throw e;
        } catch (Exception e) {
            throw new LlmException(LlmException.Kind.MALFORMED_RESPONSE, "unparseable provider response");
        }
    }

    private Duration retryAfter(HttpHeaders headers) {
        Duration fallback = Duration.ofMillis(500);
        String value = headers == null ? null : headers.getFirst("retry-after");
        Duration delay = fallback;
        if (value != null) {
            try {
                delay = Duration.ofSeconds(Long.parseLong(value.trim()));
            } catch (NumberFormatException ignored) {
                // keep fallback
            }
        }
        return delay.compareTo(props.maxBackoff()) > 0 ? props.maxBackoff() : delay;
    }

    private static void sleep(Duration d) {
        try {
            Thread.sleep(d.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Internal signal carrying a retryable failure and how long to wait before the next attempt. */
    private static final class RetryableWithDelay extends RuntimeException {
        final transient LlmException failure;
        final transient Duration delay;

        RetryableWithDelay(LlmException failure, Duration delay) {
            super(null, null, false, false);
            this.failure = failure;
            this.delay = delay;
        }
    }
}
