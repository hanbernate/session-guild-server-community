package io.github.hanbernate.guild.server.application.security;

import io.github.hanbernate.guild.api.auth.GuildAuthToken;
import io.github.hanbernate.guild.api.auth.GuildSignatures;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.config.GuildProperties;
import io.github.hanbernate.guild.server.config.NodeDirectory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Optional;

/**
 * Verifies one signed request and produces the caller principal.
 *
 * <p>No nonce is stored. The timestamp window plus command idempotency are the
 * replay defense: publish/append/report/upload are idempotent by content or
 * digest, and resume uses the token nonce as its command id. This class is a
 * pure read: it touches only the in-memory directory and the clock.</p>
 */
@Component
public class GuildAuthenticator {

    private final NodeDirectory directory;
    private final GuildProperties properties;
    private final Clock clock;

    public GuildAuthenticator(NodeDirectory directory, GuildProperties properties, Clock clock) {
        this.directory = directory;
        this.properties = properties;
        this.clock = clock;
    }

    public GuildPrincipal authenticate(SignedRequest request) {
        GuildAuthToken token;
        try {
            token = GuildAuthToken.parse(request.authToken());
        } catch (GuildException failure) {
            throw unauthorized("malformed auth token", failure);
        }

        Optional<NodeDirectory.NodeIdentity> candidate = directory.find(request.nodeId());
        if (candidate.isEmpty() || !candidate.get().enabled()) {
            throw unauthorized("node \"" + request.nodeId() + "\" is not registered or disabled");
        }
        NodeDirectory.NodeIdentity node = candidate.get();

        long now = clock.instant().getEpochSecond();
        long skew = properties.getControl().getTimestampSkew().toSeconds();
        if (Math.abs(now - token.timestamp()) > skew) {
            throw unauthorized("timestamp outside the allowed skew");
        }
        if (!MessageDigest.isEqual(
                node.fingerprint().getBytes(StandardCharsets.UTF_8),
                token.fingerprint().getBytes(StandardCharsets.UTF_8))) {
            throw unauthorized("key fingerprint does not match the registered public key");
        }
        boolean valid;
        try {
            valid = GuildSignatures.verify(
                    node.publicKey(),
                    token.canonical(request.method(), request.pathWithQuery(), request.body()),
                    token.signature());
        } catch (GuildException failure) {
            throw unauthorized("signature verification failed", failure);
        }
        if (!valid) {
            throw unauthorized("signature verification failed");
        }
        return new GuildPrincipal(node.id(), node.name(), node.authSource(), token.nonce());
    }

    private static GuildException unauthorized(String message) {
        return new GuildException(GuildErrorCode.UNAUTHORIZED, message);
    }

    private static GuildException unauthorized(String message, Throwable cause) {
        return new GuildException(GuildErrorCode.UNAUTHORIZED, message, cause);
    }
}
