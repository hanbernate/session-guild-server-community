package io.github.hanbernate.guild.server.admin.web;

import io.github.hanbernate.guild.server.config.GuildProperties;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Single-password admin sessions stored in memory behind an HttpOnly cookie.
 *
 * <p>An empty configured admin token disables the entire console. Sessions
 * expire after {@code guild.web.session-ttl}; there is no application-level
 * user database in the community edition.</p>
 */
@Component
public class WebAdminSession {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GuildProperties properties;
    private final Clock clock;
    private final Map<String, Instant> sessions = new ConcurrentHashMap<>();

    public WebAdminSession(GuildProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public boolean enabled() {
        String token = properties.getWeb().getAdminToken();
        return token != null && !token.isEmpty();
    }

    public Optional<String> login(String password) {
        if (!enabled() || password == null) {
            return Optional.empty();
        }
        byte[] expected = properties.getWeb().getAdminToken().getBytes(StandardCharsets.UTF_8);
        byte[] provided = password.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, provided)) {
            return Optional.empty();
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String sessionId = ENCODER.encodeToString(bytes);
        Instant now = clock.instant();
        Duration ttl = properties.getWeb().getSessionTtl();
        sessions.put(sessionId, ttl == null || ttl.isNegative()
                ? now.plus(Duration.ofHours(12)) : now.plus(ttl));
        purgeExpired(now);
        return Optional.of(sessionId);
    }

    public boolean valid(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return false;
        }
        Instant expiresAt = sessions.get(sessionId);
        if (expiresAt == null) {
            return false;
        }
        if (!expiresAt.isAfter(clock.instant())) {
            sessions.remove(sessionId, expiresAt);
            return false;
        }
        return true;
    }

    public void invalidate(String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
    }

    public ResponseCookie sessionCookie(String sessionId) {
        Duration ttl = properties.getWeb().getSessionTtl();
        return ResponseCookie.from(WebAdminHeaders.SESSION_COOKIE, sessionId)
                .httpOnly(true)
                .sameSite("Strict")
                .path(WebAdminHeaders.COOKIE_PATH)
                .maxAge(ttl == null || ttl.isNegative() ? Duration.ofHours(12) : ttl)
                .build();
    }

    public ResponseCookie clearedCookie() {
        return ResponseCookie.from(WebAdminHeaders.SESSION_COOKIE, "")
                .httpOnly(true)
                .sameSite("Strict")
                .path(WebAdminHeaders.COOKIE_PATH)
                .maxAge(Duration.ZERO)
                .build();
    }

    private void purgeExpired(Instant now) {
        Iterator<Map.Entry<String, Instant>> entries = sessions.entrySet().iterator();
        while (entries.hasNext()) {
            if (!entries.next().getValue().isAfter(now)) {
                entries.remove();
            }
        }
    }
}
