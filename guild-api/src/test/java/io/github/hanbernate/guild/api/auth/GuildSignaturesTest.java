package io.github.hanbernate.guild.api.auth;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildSignaturesTest {

    private static final byte[] BODY = "{\"quest\":\"render\"}".getBytes(StandardCharsets.UTF_8);

    @Test
    void canonicalTextMatchesThePlugin() {
        GuildCanonicalRequest request = GuildCanonicalRequest.of(
                "post",
                "/guild-remote/v1/quests?x=1",
                1_760_000_000L,
                "nonce-1",
                BODY
        );

        assertEquals(
                "v1\nPOST\n/guild-remote/v1/quests?x=1\n1760000000\nnonce-1\n"
                        + GuildSignatures.bodyHash(BODY),
                request.text()
        );
    }

    @Test
    void emptyBodyHashIsStable() {
        assertEquals(
                "47DEQpj8HBSa-_TImW-5JCeuQeRkm5NMpJWZG3hSuFU",
                GuildSignatures.bodyHash(new byte[0])
        );
    }

    @Test
    void signAndVerifyRoundTrip() throws Exception {
        KeyPair pair = keyPair();
        GuildCanonicalRequest request = request();

        String signature = GuildSignatures.sign(pair.getPrivate(), request);

        assertTrue(GuildSignatures.verify(pair.getPublic(), request, signature));
        assertFalse(GuildSignatures.verify(pair.getPublic(), request, signature + "x"));
        assertFalse(GuildSignatures.verify(pair.getPublic(), request, null));
    }

    @Test
    void aDifferentBodyInvalidatesTheSignature() throws Exception {
        KeyPair pair = keyPair();
        GuildCanonicalRequest request = request();
        String signature = GuildSignatures.sign(pair.getPrivate(), request);
        GuildCanonicalRequest other = GuildCanonicalRequest.of(
                "POST",
                "/guild-remote/v1/quests",
                1_760_000_000L,
                "nonce-1",
                "{\"quest\":\"other\"}".getBytes(StandardCharsets.UTF_8)
        );

        assertFalse(GuildSignatures.verify(pair.getPublic(), other, signature));
    }

    @Test
    void publicKeyAndFingerprintRoundTrip() throws Exception {
        KeyPair pair = keyPair();
        String encoded = GuildSignatures.encodePublicKey(pair.getPublic());
        PublicKey parsed = GuildSignatures.parsePublicKey(encoded);

        assertArrayEquals(pair.getPublic().getEncoded(), parsed.getEncoded());
        assertEquals(GuildSignatures.fingerprint(pair.getPublic()), GuildSignatures.fingerprint(parsed));
        assertEquals(43, GuildSignatures.fingerprint(parsed).length());
    }

    @Test
    void privateKeyPemRoundTrip() throws Exception {
        KeyPair pair = keyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        PrivateKey parsed = GuildSignatures.parsePrivateKeyPem(pem);

        assertArrayEquals(pair.getPrivate().getEncoded(), parsed.getEncoded());
        assertNotEquals(0, GuildSignatures.sign(parsed, request()).length());
    }

    @Test
    void rejectsMalformedInputs() {
        assertThrows(IllegalArgumentException.class, () -> GuildSignatures.parsePublicKey(""));
        assertThrows(IllegalArgumentException.class, () -> GuildSignatures.parsePrivateKeyPem(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new GuildCanonicalRequest("GET", "", 1L, "n", "h"));
    }

    @Test
    void singleHeaderTokenRoundTrips() throws Exception {
        KeyPair pair = keyPair();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        GuildAuthToken token = GuildSignatures.issueToken(
                pair.getPrivate(),
                fingerprint,
                "POST",
                "/guild-remote/v1/quests",
                BODY,
                1_760_000_000L,
                "nonce-1"
        );

        assertTrue(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/quests",
                BODY,
                300,
                1_760_000_010L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/quests",
                "other".getBytes(StandardCharsets.UTF_8),
                300,
                1_760_000_010L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/quests",
                BODY,
                300,
                1_760_000_301L
        ));
    }

    @Test
    void tokenRejectsWrongFingerprintAndMalformedValue() throws Exception {
        KeyPair pair = keyPair();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        GuildAuthToken token = GuildSignatures.issueToken(
                pair.getPrivate(), fingerprint, "GET", "/guild-remote/v1/identity", new byte[0],
                1_760_000_000L, "nonce-1"
        );

        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(), "wrong", token.encode(), "GET", "/guild-remote/v1/identity",
                new byte[0], 300, 1_760_000_000L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(), fingerprint, "v1.bad", "GET", "/guild-remote/v1/identity",
                new byte[0], 300, 1_760_000_000L
        ));
        assertEquals("v1.1760000000.nonce-1." + fingerprint + "." + token.signature(),
                token.encode());
    }

    private static GuildCanonicalRequest request() {
        return GuildCanonicalRequest.of(
                "POST",
                "/guild-remote/v1/quests",
                1_760_000_000L,
                "nonce-1",
                BODY
        );
    }

    private static KeyPair keyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }
}
