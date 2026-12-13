package io.github.hanbernate.guild.api.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;

/**
 * Ed25519 helpers for the guild signed-request protocol.
 *
 * <p>This class uses only the JDK. It is here rather than in a server module
 * so the community and enterprise editions cannot drift on canonicalization or
 * key encoding.</p>
 */
public final class GuildSignatures {

    private static final String ALGORITHM = "Ed25519";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final Base64.Decoder MIME_DECODER = Base64.getMimeDecoder();
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int NONCE_BYTES = 16;

    private GuildSignatures() {
    }

    /** Fresh base64url nonce for one request; 16 random bytes. */
    public static String newNonce() {
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        return URL_ENCODER.encodeToString(nonce);
    }

    /**
     * Build the single {@code X-Guild-Auth} credential for one request.
     */
    public static GuildAuthToken issueToken(
            PrivateKey privateKey,
            String fingerprint,
            String method,
            String pathWithQuery,
            byte[] body
    ) throws GeneralSecurityException {
        return issueToken(
                privateKey,
                fingerprint,
                method,
                pathWithQuery,
                body,
                Instant.now().getEpochSecond(),
                newNonce()
        );
    }

    /** Deterministic overload for tests and clock-controlled callers. */
    public static GuildAuthToken issueToken(
            PrivateKey privateKey,
            String fingerprint,
            String method,
            String pathWithQuery,
            byte[] body,
            long timestamp,
            String nonce
    ) throws GeneralSecurityException {
        GuildCanonicalRequest request = GuildCanonicalRequest.of(
                method, pathWithQuery, timestamp, nonce, body
        );
        String signature = sign(privateKey, request);
        return new GuildAuthToken(GuildAuthToken.VERSION, timestamp, nonce, fingerprint, signature);
    }

    /**
     * Verify the single credential against a request and the expected public
     * key fingerprint. Malformed tokens, stale timestamps, fingerprint
     * mismatches and bad signatures all return {@code false}; nonce replay is
     * the caller's store.
     */
    public static boolean verifyToken(
            PublicKey publicKey,
            String expectedFingerprint,
            String encodedToken,
            String method,
            String pathWithQuery,
            byte[] body,
            long maxSkewSeconds,
            long nowEpochSeconds
    ) throws GeneralSecurityException {
        if (publicKey == null || expectedFingerprint == null || encodedToken == null) {
            return false;
        }
        GuildAuthToken token;
        try {
            token = GuildAuthToken.parse(encodedToken);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        if (Math.abs(nowEpochSeconds - token.timestamp()) > maxSkewSeconds) {
            return false;
        }
        if (!MessageDigest.isEqual(
                expectedFingerprint.getBytes(StandardCharsets.UTF_8),
                token.fingerprint().getBytes(StandardCharsets.UTF_8)
        )) {
            return false;
        }
        return verify(publicKey, token.canonical(method, pathWithQuery, body), token.signature());
    }

    /** base64url SHA-256 of the raw body; a null body means an empty body. */
    public static String bodyHash(byte[] body) {
        MessageDigest digest = sha256();
        digest.update(body == null ? new byte[0] : body);
        return URL_ENCODER.encodeToString(digest.digest());
    }

    /** Sign the canonical text and return a base64url signature. */
    public static String sign(PrivateKey privateKey, GuildCanonicalRequest request)
            throws GeneralSecurityException {
        Signature signature = Signature.getInstance(ALGORITHM);
        signature.initSign(privateKey);
        signature.update(request.text().getBytes(StandardCharsets.UTF_8));
        return URL_ENCODER.encodeToString(signature.sign());
    }

    /**
     * Verify a base64url signature. A malformed signature returns {@code false};
     * an unavailable algorithm or invalid key is reported as an exception.
     */
    public static boolean verify(PublicKey publicKey, GuildCanonicalRequest request, String signature)
            throws GeneralSecurityException {
        if (publicKey == null || request == null || signature == null || signature.isBlank()) {
            return false;
        }
        byte[] decoded;
        try {
            decoded = URL_DECODER.decode(signature);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        Signature verifier = Signature.getInstance(ALGORITHM);
        verifier.initVerify(publicKey);
        verifier.update(request.text().getBytes(StandardCharsets.UTF_8));
        try {
            return verifier.verify(decoded);
        } catch (SignatureException ex) {
            return false;
        }
    }

    /** base64url SHA-256 of the SPKI DER public key. */
    public static String fingerprint(PublicKey publicKey) {
        MessageDigest digest = sha256();
        digest.update(publicKey.getEncoded());
        return URL_ENCODER.encodeToString(digest.digest());
    }

    /** base64url SPKI DER, the format carried in {@code publicKey}. */
    public static String encodePublicKey(PublicKey publicKey) {
        return URL_ENCODER.encodeToString(publicKey.getEncoded());
    }

    /** Parse a base64url (or standard base64) SPKI DER public key. */
    public static PublicKey parsePublicKey(String encoded) throws GeneralSecurityException {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("public key must not be blank");
        }
        String value = encoded.trim();
        byte[] der;
        try {
            der = URL_DECODER.decode(value);
        } catch (IllegalArgumentException ex) {
            der = Base64.getDecoder().decode(value);
        }
        return KeyFactory.getInstance(ALGORITHM).generatePublic(new X509EncodedKeySpec(der));
    }

    /** Parse a PKCS#8 PEM private key, including the BEGIN/END header lines. */
    public static PrivateKey parsePrivateKeyPem(String pem) throws GeneralSecurityException {
        if (pem == null || pem.isBlank()) {
            throw new IllegalArgumentException("private key PEM must not be blank");
        }
        String base64 = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        if (base64.isEmpty()) {
            throw new IllegalArgumentException("private key PEM contains no key material");
        }
        byte[] der = MIME_DECODER.decode(base64);
        return KeyFactory.getInstance(ALGORITHM).generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    /** Lowercase hex SHA-256, used for request hashes and content checks. */
    public static String sha256Hex(byte[] bytes) {
        byte[] digest = sha256().digest(bytes);
        char[] out = new char[digest.length * 2];
        for (int i = 0; i < digest.length; i++) {
            int value = digest[i] & 0xff;
            out[i * 2] = HEX[value >>> 4];
            out[i * 2 + 1] = HEX[value & 0x0f];
        }
        return new String(out);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", ex);
        }
    }
}
