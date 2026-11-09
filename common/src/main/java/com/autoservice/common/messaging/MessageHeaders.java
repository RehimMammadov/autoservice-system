package com.autoservice.common.messaging;

public final class MessageHeaders {

    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String EVENT_ID = "X-Event-Id";
    public static final String EVENT_TYPE = "X-Event-Type";
    public static final String MDC_CORRELATION_ID = "correlationId";
    public static final String USER_NAME = "X-User-Name";
    public static final String USER_ROLES = "X-User-Roles";

    private MessageHeaders() {
    }
}