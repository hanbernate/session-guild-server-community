package io.github.hanbernate.guild.api.auth;

import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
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
 * Signature helpers for the guild signed-request protocol.
 *
 * <p>Both Ed25519 and RSA node keys are accepted. The signature algorithm is
 * derived from the key, not carried in the token, so the wire format stays
 * identical for every supported key type: a node is identified by the SPKI key
 * registered for its id.</p>
 *
 * <p>This class uses only the JDK. It is here rather than in a server module
 * so the community and enterprise editions cannot drift on canonicalization or
 * key encoding.</p>
 */
public final class GuildSignatures {

    /** JCA name for Ed25519 keys and signatures. */
    public static final String ED25519 = "Ed25519";
    /** Algorithm string SunEC reports for Ed25519 keys; the curve is Ed25519. */
    public static final String EDDSA = "EdDSA";
    /** JCA key family for RSA keys. */
    public static final String RSA = "RSA";
    /** JCA signature for RSA keys: RSASSA-PKCS1-v1_5 with SHA-256. */
    public static final String RSA_SIGNATURE = "SHA256withRSA";

    private static final String[] KEY_FAMILIES = {ED25519, RSA};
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
    ) {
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
    ) {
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
    ) {
        if (publicKey == null || expectedFingerprint == null || encodedToken == null) {
            return false;
        }
        GuildAuthToken token;
        try {
            token = GuildAuthToken.parse(encodedToken);
        } catch (GuildException ex) {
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

    /**
     * Sign the canonical text with the algorithm implied by {@code privateKey}
     * (Ed25519 or SHA256withRSA) and return a base64url signature.
     */
    public static String sign(PrivateKey privateKey, GuildCanonicalRequest request) {
        try {
            Signature signature = Signature.getInstance(signatureAlgorithm(privateKey));
            signature.initSign(privateKey);
            signature.update(request.text().getBytes(StandardCharsets.UTF_8));
            return URL_ENCODER.encodeToString(signature.sign());
        } catch (GeneralSecurityException failure) {
            throw new GuildException(GuildErrorCode.SERVER,
                    "could not sign request", failure);
        }
    }

    /**
     * Verify a base64url signature. A malformed signature returns {@code false};
     * an unavailable algorithm or invalid key is reported as an exception.
     */
    public static boolean verify(PublicKey publicKey, GuildCanonicalRequest request, String signature) {
        if (publicKey == null || request == null || signature == null || signature.isBlank()) {
            return false;
        }
        byte[] decoded;
        try {
            decoded = URL_DECODER.decode(signature);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        Signature verifier;
        try {
            verifier = Signature.getInstance(signatureAlgorithm(publicKey));
            verifier.initVerify(publicKey);
            verifier.update(request.text().getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException failure) {
            throw new GuildException(GuildErrorCode.SERVER,
                    "could not verify request", failure);
        }
        try {
            return verifier.verify(decoded);
        } catch (SignatureException ex) {
            return false;
        }
    }

    /**
     * JCA signature name for a node key: {@link #ED25519} for Ed25519 keys,
     * {@link #RSA_SIGNATURE} for RSA keys. Unknown key families are rejected.
     */
    public static String signatureAlgorithm(Key key) {
        String algorithm = key == null ? null : key.getAlgorithm();
        if (algorithm == null || algorithm.isBlank()) {
            throw new GuildException(GuildErrorCode.REQUEST, "key algorithm is required");
        }
        if (ED25519.equalsIgnoreCase(algorithm) || EDDSA.equalsIgnoreCase(algorithm)) {
            return ED25519;
        }
        if (RSA.equalsIgnoreCase(algorithm)) {
            return RSA_SIGNATURE;
        }
        throw new GuildException(GuildErrorCode.REQUEST,
                "unsupported key algorithm: " + algorithm);
    }

    /** Protocol auth source for a node key ({@code ed25519} or {@code rsa}). */
    public static String authSource(Key key) {
        return ED25519.equals(signatureAlgorithm(key))
                ? GuildProtocol.AUTH_ED25519
                : GuildProtocol.AUTH_RSA;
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

    /** Parse a base64url (or standard base64) Ed25519 or RSA SPKI DER public key. */
    public static PublicKey parsePublicKey(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "public key must not be blank");
        }
        String value = encoded.trim();
        byte[] der;
        try {
            der = URL_DECODER.decode(value);
        } catch (IllegalArgumentException ex) {
            try {
                der = Base64.getDecoder().decode(value);
            } catch (IllegalArgumentException decodeFailure) {
                throw new GuildException(GuildErrorCode.REQUEST,
                        "public key is not valid base64", decodeFailure);
            }
        }
        X509EncodedKeySpec spec = new X509EncodedKeySpec(der);
        GeneralSecurityException lastFailure = null;
        for (String family : KEY_FAMILIES) {
            try {
                return KeyFactory.getInstance(family).generatePublic(spec);
            } catch (GeneralSecurityException ex) {
                lastFailure = ex;
            }
        }
        throw new GuildException(GuildErrorCode.REQUEST,
                "public key is neither Ed25519 nor RSA SPKI DER", lastFailure);
    }

    /** Parse an Ed25519 or RSA PKCS#8 PEM private key, including the header lines. */
    public static PrivateKey parsePrivateKeyPem(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "private key PEM must not be blank");
        }
        String base64 = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        if (base64.isEmpty()) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "private key PEM contains no key material");
        }
        byte[] der;
        try {
            der = MIME_DECODER.decode(base64);
        } catch (IllegalArgumentException failure) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "private key PEM is not valid base64", failure);
        }
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(der);
        GeneralSecurityException lastFailure = null;
        for (String family : KEY_FAMILIES) {
            try {
                return KeyFactory.getInstance(family).generatePrivate(spec);
            } catch (GeneralSecurityException ex) {
                lastFailure = ex;
            }
        }
        throw new GuildException(GuildErrorCode.REQUEST,
                "private key is neither Ed25519 nor RSA PKCS#8 DER", lastFailure);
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
            throw new GuildException(GuildErrorCode.SERVER,
                    "SHA-256 is required by the Java platform", ex);
        }
    }
}
