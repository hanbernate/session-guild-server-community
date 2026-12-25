package io.github.hanbernate.guild.api.auth;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

/**
 * The single opaque credential carried in {@code X-Guild-Auth}.
 *
 * <p>Format (dot-separated, no padding):</p>
 *
 * <pre>
 * v1.&lt;timestamp&gt;.&lt;nonce&gt;.&lt;fingerprint&gt;.&lt;signature&gt;
 * </pre>
 *
 * <p>The signature covers the canonical request from
 * {@link GuildCanonicalRequest}. It is Ed25519 or SHA256withRSA, chosen by the
 * key registered for the node, never by a field in this token. Timestamp, nonce
 * and key fingerprint travel inside the string; {@code X-Guild-Node} is the
 * only other auth header.</p>
 */
public record GuildAuthToken(
        int version,
        long timestamp,
        String nonce,
        String fingerprint,
        String signature
) {

    public static final int VERSION = 1;
    private static final String PREFIX = "v1";

    public GuildAuthToken {
        if (version != VERSION) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "unsupported auth token version: " + version);
        }
        if (timestamp < 0) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "timestamp must not be negative");
        }
        nonce = ValidationUtils.requireNonBlank(nonce, "nonce");
        fingerprint = ValidationUtils.requireNonBlank(fingerprint, "fingerprint");
        signature = ValidationUtils.requireNonBlank(signature, "signature");
    }

    public String encode() {
        return PREFIX + "." + timestamp + "." + nonce + "." + fingerprint + "." + signature;
    }

    public static GuildAuthToken parse(String encoded) {
        ValidationUtils.requireNonBlank(encoded, "auth token");
        String[] parts = encoded.split("\\.", 5);
        if (parts.length != 5) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "auth token must have five dot-separated parts");
        }
        if (!PREFIX.equals(parts[0])) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "unsupported auth token prefix: " + parts[0]);
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(parts[1]);
        } catch (NumberFormatException ex) {
            throw new GuildException(GuildErrorCode.UNAUTHORIZED,
                    "auth token timestamp is not a number", ex);
        }
        return new GuildAuthToken(VERSION, timestamp, parts[2], parts[3], parts[4]);
    }

    /** Canonical request this token signs for one HTTP call. */
    public GuildCanonicalRequest canonical(String method, String pathWithQuery, byte[] body) {
        return GuildCanonicalRequest.of(method, pathWithQuery, timestamp, nonce, body);
    }
}
