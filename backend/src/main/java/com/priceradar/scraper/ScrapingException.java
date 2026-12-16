package com.priceradar.scraper;

/**
 * Falha de coleta. {@code retryable} indica se uma nova tentativa pode ter sucesso
 * (timeout, erro 5xx, 429) ou se é definitiva (URL inválida, 404, bloqueio, HTML sem preço).
 */
public class ScrapingException extends RuntimeException {

    public enum Reason {
        INVALID_URL,
        BLOCKED_BY_POLICY,
        ACCESS_DENIED,
        NOT_FOUND,
        HTTP_ERROR,
        CONNECTION_ERROR,
        TIMEOUT,
        UNSUPPORTED_CONTENT,
        PARSE_ERROR,
        VALIDATION_ERROR
    }

    private final Reason reason;
    private final boolean retryable;

    public ScrapingException(Reason reason, String message, boolean retryable) {
        super(message);
        this.reason = reason;
        this.retryable = retryable;
    }

    public ScrapingException(Reason reason, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.reason = reason;
        this.retryable = retryable;
    }

    public static ScrapingException permanent(Reason reason, String message) {
        return new ScrapingException(reason, message, false);
    }

    public Reason getReason() {
        return reason;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
