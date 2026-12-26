package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.server.adapter.in.security.ErrorEnvelopeWriter;
import io.github.hanbernate.guild.server.adapter.in.security.TraceIds;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.URI;

/**
 * Browser boundary of the community admin console.
 *
 * <p>Rejects every request when the admin token is empty, checks same-origin
 * Origin/Referer, and validates the HttpOnly session cookie before the
 * {@code X-Guild-Web-Request: 1} CSRF header on authenticated endpoints (so a
 * request with neither gets 401). Logout is idempotent: with a valid CSRF header
 * it succeeds even when no session exists.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class WebAdminFilter implements WebFilter {

    private static final String API_PREFIX = "/api/web";
    private static final String PAGE_PREFIX = "/admin";

    private final WebAdminSession sessions;
    private final ErrorEnvelopeWriter errors;

    public WebAdminFilter(WebAdminSession sessions, ErrorEnvelopeWriter errors) {
        this.sessions = sessions;
        this.errors = errors;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        boolean api = path.equals(API_PREFIX) || path.startsWith(API_PREFIX + "/");
        boolean page = path.equals(PAGE_PREFIX) || path.startsWith(PAGE_PREFIX + "/");
        if (!api && !page) {
            return chain.filter(exchange);
        }
        if (!sessions.enabled()) {
            // The console entry page remains reachable, but no admin API exists.
            return api
                    ? fail(exchange, GuildErrorCode.NOT_FOUND, "admin console is disabled")
                    : chain.filter(exchange);
        }
        if (!api) {
            return chain.filter(exchange);
        }
        if (!sameOrigin(exchange)) {
            return fail(exchange, GuildErrorCode.FORBIDDEN,
                    "cross-origin admin request is rejected");
        }
        if (path.equals(API_PREFIX + "/login")) {
            return chain.filter(exchange);
        }
        String cookie = cookie(exchange, WebAdminHeaders.SESSION_COOKIE);
        if (path.equals(API_PREFIX + "/logout")) {
            // Logout is idempotent: CSRF is still required, but no session is.
            if (!hasCsrf(exchange)) {
                return csrfFailure(exchange);
            }
            sessions.invalidate(cookie);
            return chain.filter(exchange);
        }
        if (!sessions.valid(cookie)) {
            return fail(exchange, GuildErrorCode.UNAUTHORIZED,
                    "admin session is missing or expired");
        }
        if (!hasCsrf(exchange)) {
            return csrfFailure(exchange);
        }
        return chain.filter(exchange);
    }

    private static String cookie(ServerWebExchange exchange, String name) {
        return exchange.getRequest().getCookies().getFirst(name) == null
                ? null : exchange.getRequest().getCookies().getFirst(name).getValue();
    }

    private static boolean sameOrigin(ServerWebExchange exchange) {
        HttpHeaders headers = exchange.getRequest().getHeaders();
        String origin = headers.getFirst(HttpHeaders.ORIGIN);
        if (origin == null || origin.isBlank() || "*".equals(origin)) {
            origin = headers.getFirst(HttpHeaders.REFERER);
        }
        if (origin == null || origin.isBlank()) {
            return true;
        }
        try {
            URI source = URI.create(origin);
            URI target = exchange.getRequest().getURI();
            return originOf(source.getScheme(), source.getHost(), source.getPort())
                    .equals(originOf(target.getScheme(), target.getHost(), target.getPort()));
        } catch (IllegalArgumentException failure) {
            return false;
        }
    }

    private static String originOf(String scheme, String host, int port) {
        String normalizedScheme = scheme == null ? "" : scheme.toLowerCase(java.util.Locale.ROOT);
        String normalizedHost = host == null ? "" : host.toLowerCase(java.util.Locale.ROOT);
        int effectivePort = port == -1
                ? ("https".equals(normalizedScheme) ? 443 : 80) : port;
        return normalizedScheme + "://" + normalizedHost + ":" + effectivePort;
    }

    private static boolean hasCsrf(ServerWebExchange exchange) {
        return WebAdminHeaders.CSRF_VALUE.equals(
                exchange.getRequest().getHeaders().getFirst(WebAdminHeaders.CSRF_HEADER));
    }

    private Mono<Void> csrfFailure(ServerWebExchange exchange) {
        return fail(exchange, GuildErrorCode.FORBIDDEN,
                "X-Guild-Web-Request: " + WebAdminHeaders.CSRF_VALUE + " header is required");
    }

    private Mono<Void> fail(ServerWebExchange exchange, GuildErrorCode code, String message) {
        return errors.write(exchange, code, message, TraceIds.current(exchange));
    }
}
