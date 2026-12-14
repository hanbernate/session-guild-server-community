package io.github.hanbernate.guild.server.adapter.in.security;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Writes the shared failure envelope for failures raised before the controller.
 *
 * <p>The controller owns mapping for orchestrator failures; this writer owns
 * the authentication filter's failures. Both produce {@code code/error/traceId}
 * so a plugin sees one shape.</p>
 */
@Component
public class ErrorEnvelopeWriter {

    private final DefaultDataBufferFactory buffers = new DefaultDataBufferFactory();

    public Mono<Void> write(
            ServerWebExchange exchange,
            GuildErrorCode code,
            String message,
            String traceId
    ) {
        String body = "{\"code\":" + quote(code.wireCode())
                + ",\"error\":" + quote(message)
                + ",\"traceId\":" + quote(traceId)
                + ",\"data\":null}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(org.springframework.http.HttpStatusCode.valueOf(code.httpStatus()));
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().setContentLength(bytes.length);
        DataBuffer buffer = buffers.wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        escaped.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (c < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
                }
            }
        }
        return escaped.append('"').toString();
    }
}
