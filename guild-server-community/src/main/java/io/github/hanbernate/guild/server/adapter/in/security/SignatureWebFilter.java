package io.github.hanbernate.guild.server.adapter.in.security;

import io.github.hanbernate.guild.api.GuildHeaders;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.security.SignedRequest;
import io.github.hanbernate.guild.server.application.security.GuildAuthenticator;
import io.github.hanbernate.guild.server.config.GuildProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Verifies the signed control route before any controller runs.
 *
 * <p>The body is cached as raw bytes so the signature covers exactly what the
 * client sent. The one exception is {@code POST /blobs}: the plugin signs the
 * empty body before streaming, so the filter must not consume the stream.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class SignatureWebFilter implements WebFilter {

    private final GuildAuthenticator authenticator;
    private final ErrorEnvelopeWriter errors;
    private final GuildProperties properties;

    public SignatureWebFilter(
            GuildAuthenticator authenticator,
            ErrorEnvelopeWriter errors,
            GuildProperties properties
    ) {
        this.authenticator = authenticator;
        this.errors = errors;
        this.properties = properties;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String controlPath = properties.getControl().getPath();
        String path = request.getPath().value();
        if (!path.startsWith(controlPath)) {
            return chain.filter(exchange);
        }

        String nodeId = request.getHeaders().getFirst(GuildHeaders.NODE);
        String authToken = request.getHeaders().getFirst(GuildHeaders.AUTH);
        if (nodeId == null || nodeId.isBlank()) {
            return fail(exchange, "missing X-Guild-Node header");
        }
        if (authToken == null || authToken.isBlank()) {
            return fail(exchange, "missing X-Guild-Auth header");
        }

        boolean streamingUpload = HttpMethod.POST.equals(request.getMethod())
                && path.equals(controlPath + "/blobs");
        Mono<byte[]> body = streamingUpload
                ? Mono.just(new byte[0])
                : readBody(request, properties.getControl().getMaxBodyBytes());

        return body
                .flatMap(bytes -> authenticateAndContinue(exchange, request, nodeId, authToken, path, bytes, chain))
                .onErrorResume(GuildException.class, failure -> errors.write(
                        exchange, failure.code(), failure.getMessage(), TraceIds.current(exchange)))
                .onErrorResume(DataBufferLimitException.class, failure -> errors.write(
                        exchange,
                        GuildErrorCode.QUOTA_EXCEEDED,
                        "request body exceeds " + properties.getControl().getMaxBodyBytes(),
                        TraceIds.current(exchange)));
    }

    private Mono<byte[]> readBody(ServerHttpRequest request, DataSize maxBodyBytes) {
        int limit = Math.toIntExact(maxBodyBytes.toBytes());
        return DataBufferUtils.join(request.getBody(), limit)
                .map(SignatureWebFilter::readAndRelease)
                .defaultIfEmpty(new byte[0]);
    }

    private Mono<Void> authenticateAndContinue(
            ServerWebExchange exchange,
            ServerHttpRequest request,
            String nodeId,
            String authToken,
            String path,
            byte[] body,
            WebFilterChain chain
    ) {
        String rawPath = request.getURI().getRawPath();
        String rawQuery = request.getURI().getRawQuery();
        String pathWithQuery = rawQuery == null || rawQuery.isEmpty()
                ? rawPath
                : rawPath + "?" + rawQuery;

        GuildPrincipal principal;
        try {
            principal = authenticator.authenticate(new SignedRequest(
                    request.getMethod().name(), pathWithQuery, body, nodeId, authToken));
        } catch (IllegalArgumentException failure) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED, "malformed X-Guild-Node header");
        }

        ServerWebExchange effective = exchange;
        boolean streamingUpload = HttpMethod.POST.equals(request.getMethod())
                && path.equals(properties.getControl().getPath() + "/blobs");
        if (!streamingUpload) {
            effective = exchange.mutate()
                    .request(new CachedBodyRequestDecorator(request, body))
                    .build();
        }
        effective.getAttributes().put(GuildPrincipal.ATTRIBUTE, principal);
        return chain.filter(effective);
    }

    private Mono<Void> fail(ServerWebExchange exchange, String message) {
        return errors.write(exchange, GuildErrorCode.UNAUTHORIZED, message, TraceIds.current(exchange));
    }

    private static byte[] readAndRelease(DataBuffer buffer) {
        try {
            byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            return bytes;
        } finally {
            DataBufferUtils.release(buffer);
        }
    }
}
