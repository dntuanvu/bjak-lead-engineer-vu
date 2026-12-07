package com.vudinh.careerai.llm;

/** Typed provider failure. Messages never contain the API key, the prompt or the response body. */
public class LlmException extends RuntimeException {

    public enum Kind {
        NOT_CONFIGURED(false),
        TIMEOUT(true),
        RATE_LIMITED(true),
        SERVER_ERROR(true),
        NETWORK(true),
        CLIENT_ERROR(false),
        REFUSED(false),
        MALFORMED_RESPONSE(false);

        private final boolean retryable;

        Kind(boolean retryable) {
            this.retryable = retryable;
        }

        public boolean retryable() {
            return retryable;
        }
    }

    private final Kind kind;

    public LlmException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
