package io.github.hanbernate.guild.api.auth;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.util.Locale;

/**
 * The exact text a node signature (Ed25519 or RSA) covers.
 *
 * <pre>
 * v1
 * {@code <METHOD>}
 * {@code <path + query>}
 * {@code <timestamp>}
 * {@code <nonce>}
 * {@code <base64url(sha256(raw body))>}
 * </pre>
 *
 * <p>No trailing newline. The method is upper-cased; the path must already be
 * the raw path and query (not URL-decoded).</p>
 */
public record GuildCanonicalRequest(
        String method,
        String pathWithQuery,
        long timestamp,
        String nonce,
        String bodyHash
) {

    public GuildCanonicalRequest {
        method = ValidationUtils.requireNonBlank(method, "method").toUpperCase(Locale.ROOT);
        pathWithQuery = ValidationUtils.requireNonBlank(pathWithQuery, "pathWithQuery");
        if (timestamp < 0) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "timestamp must not be negative");
        }
        nonce = ValidationUtils.requireNonBlank(nonce, "nonce");
        bodyHash = ValidationUtils.requireNonBlank(bodyHash, "bodyHash");
    }

    public static GuildCanonicalRequest of(
            String method,
            String pathWithQuery,
            long timestamp,
            String nonce,
            byte[] body
    ) {
        return new GuildCanonicalRequest(
                method,
                pathWithQuery,
                timestamp,
                nonce,
                GuildSignatures.bodyHash(body)
        );
    }

    public String text() {
        return "v1\n" + method + "\n" + pathWithQuery + "\n" + timestamp + "\n" + nonce + "\n" + bodyHash;
    }
}
