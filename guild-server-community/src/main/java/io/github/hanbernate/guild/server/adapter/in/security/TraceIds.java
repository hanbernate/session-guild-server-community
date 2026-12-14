package io.github.hanbernate.guild.server.adapter.in.security;

import org.springframework.web.server.ServerWebExchange;

import java.util.UUID;

/** Correlation id shared by the error envelope, logs and the response header. */
public final class TraceIds {

    public static final String ATTRIBUTE = "io.github.hanbernate.guild.traceId";
    public static final String HEADER = "X-Guild-Trace-Id";

    private TraceIds() {
    }

    public static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static String current(ServerWebExchange exchange) {
        Object value = exchange.getAttributes().get(ATTRIBUTE);
        return value instanceof String text && !text.isBlank() ? text : newId();
    }
}
