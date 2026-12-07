package com.vudinh.careerai.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** HTTP-level tests against a mocked Anthropic endpoint (no network, fake key). */
class AnthropicClientTest {

    private static final String URL = "https://api.test/v1/messages";
    private MockRestServiceServer server;
    private AnthropicClient client;

    @BeforeEach
    void setUp() {
        client = clientWith("test-key");
    }

    private AnthropicClient clientWith(String key) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        var props = new LlmProperties(key, "claude-haiku-5-5", "https://api.test", Duration.ofSeconds(1),
                Duration.ofSeconds(1), 1, Duration.ofMillis(5), 512, "low");
        return new AnthropicClient(builder.build(), props, new ObjectMapper());
    }

    private static String ok(String stopReason, String content) {
        return """
                {"model":"claude-haiku-5-5","stop_reason":"%s","content":%s,
                 "usage":{"input_tokens":1200,"output_tokens":45}}""".formatted(stopReason, content);
    }

    private static final String TEXT = "[{\"type\":\"text\",\"text\":\"{\\\"a\\\":1}\"}]";

    @Test
    void sendsStructuredOutputRequestAndParsesUsage() {
        server.expect(once(), requestTo(URL))
                .andExpect(header("x-api-key", "test-key"))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(jsonPath("$.model").value("claude-haiku-5-5"))
                .andExpect(jsonPath("$.output_config.format.type").value("json_schema"))
                .andExpect(jsonPath("$.output_config.effort").value("low"))
                .andRespond(withSuccess(ok("end_turn", TEXT), MediaType.APPLICATION_JSON));

        AnthropicClient.Completion c = client.complete("sys", "user", Map.of("type", "object"));
        assertThat(c.text()).isEqualTo("{\"a\":1}");
        assertThat(c.inputTokens()).isEqualTo(1200);
        assertThat(c.outputTokens()).isEqualTo(45);
        server.verify();
    }

    @Test
    void rateLimitIsRetriedOnceThenSucceeds() {
        HttpHeaders retryAfter = new HttpHeaders();
        retryAfter.add("retry-after", "30"); // capped to maxBackoff (5 ms)
        server.expect(once(), requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(retryAfter));
        server.expect(once(), requestTo(URL)).andRespond(withSuccess(ok("end_turn", TEXT), MediaType.APPLICATION_JSON));

        assertThat(client.complete("s", "u", Map.of()).text()).isEqualTo("{\"a\":1}");
        server.verify();
    }

    @Test
    void persistentRateLimitFailsAfterBoundedRetries() {
        server.expect(times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatThrownBy(() -> client.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.RATE_LIMITED));
        server.verify();
    }

    @Test
    void timeoutIsRetriedThenTyped() {
        server.expect(times(2), requestTo(URL)).andRespond(withException(new SocketTimeoutException("read timed out")));
        assertThatThrownBy(() -> client.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.TIMEOUT));
        server.verify();
    }

    @Test
    void serverErrorIsTypedAndClientErrorIsNotRetried() {
        server.expect(times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> client.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.SERVER_ERROR));
        server.verify();

        AnthropicClient fresh = clientWith("test-key");
        server.expect(once(), requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> fresh.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.CLIENT_ERROR));
        server.verify();
    }

    @Test
    void refusalTruncationAndGarbageAreTyped() {
        server.expect(once(), requestTo(URL)).andRespond(withSuccess(ok("refusal", "[]"), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.REFUSED));

        AnthropicClient c2 = clientWith("k");
        server.expect(once(), requestTo(URL)).andRespond(withSuccess(ok("max_tokens", TEXT), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> c2.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.MALFORMED_RESPONSE));

        AnthropicClient c3 = clientWith("k");
        server.expect(once(), requestTo(URL)).andRespond(withSuccess("<html>oops</html>", MediaType.TEXT_HTML));
        assertThatThrownBy(() -> c3.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> assertThat(e.kind()).isEqualTo(LlmException.Kind.MALFORMED_RESPONSE));
    }

    @Test
    void missingKeyFailsWithoutAnyHttpCall() {
        AnthropicClient noKey = clientWith("");
        assertThatThrownBy(() -> noKey.complete("s", "u", Map.of()))
                .isInstanceOfSatisfying(LlmException.class, e -> {
                    assertThat(e.kind()).isEqualTo(LlmException.Kind.NOT_CONFIGURED);
                    assertThat(e.getMessage()).doesNotContain("test-key");
                });
        server.verify();
    }
}
