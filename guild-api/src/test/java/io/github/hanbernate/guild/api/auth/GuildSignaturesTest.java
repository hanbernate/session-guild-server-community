package io.github.hanbernate.guild.api.auth;

import io.github.hanbernate.guild.api.GuildProtocol;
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

    private static final byte[] BODY = "{\"commission\":\"render\"}".getBytes(StandardCharsets.UTF_8);

    @Test
    void canonicalTextMatchesThePlugin() {
        GuildCanonicalRequest request = GuildCanonicalRequest.of(
                "post",
                "/guild-remote/v1/commissions?x=1",
                1_760_000_000L,
                "nonce-1",
                BODY
        );

        assertEquals(
                "v1\nPOST\n/guild-remote/v1/commissions?x=1\n1760000000\nnonce-1\n"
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
    void rsaSignAndVerifyRoundTrip() throws Exception {
        KeyPair pair = rsaKeyPair();
        GuildCanonicalRequest request = request();

        String signature = GuildSignatures.sign(pair.getPrivate(), request);

        assertTrue(GuildSignatures.verify(pair.getPublic(), request, signature));
        assertFalse(GuildSignatures.verify(pair.getPublic(), request, signature + "x"));
        assertFalse(GuildSignatures.verify(pair.getPublic(), request, null));
    }

    @Test
    void signatureAlgorithmAndAuthSourceFollowTheKey() throws Exception {
        KeyPair ed25519 = keyPair();
        KeyPair rsa = rsaKeyPair();

        assertEquals("Ed25519", GuildSignatures.signatureAlgorithm(ed25519.getPrivate()));
        assertEquals("SHA256withRSA", GuildSignatures.signatureAlgorithm(rsa.getPrivate()));
        assertEquals(GuildProtocol.AUTH_ED25519, GuildSignatures.authSource(ed25519.getPublic()));
        assertEquals(GuildProtocol.AUTH_RSA, GuildSignatures.authSource(rsa.getPublic()));
        io.github.hanbernate.guild.api.error.GuildException unsupported =
                assertThrows(io.github.hanbernate.guild.api.error.GuildException.class,
                        () -> GuildSignatures.signatureAlgorithm(
                                KeyPairGenerator.getInstance("EC").generateKeyPair().getPublic()));
        assertEquals(io.github.hanbernate.guild.api.error.GuildErrorCode.REQUEST, unsupported.code());
    }

    @Test
    void ed25519AndRsaSignaturesDoNotCrossVerify() throws Exception {
        KeyPair ed25519 = keyPair();
        KeyPair rsa = rsaKeyPair();
        GuildCanonicalRequest request = request();

        String edSignature = GuildSignatures.sign(ed25519.getPrivate(), request);
        String rsaSignature = GuildSignatures.sign(rsa.getPrivate(), request);

        assertFalse(GuildSignatures.verify(rsa.getPublic(), request, edSignature));
        assertFalse(GuildSignatures.verify(ed25519.getPublic(), request, rsaSignature));
        assertTrue(GuildSignatures.verify(ed25519.getPublic(), request, edSignature));
        assertTrue(GuildSignatures.verify(rsa.getPublic(), request, rsaSignature));
    }

    @Test
    void aDifferentBodyInvalidatesTheSignature() throws Exception {
        KeyPair pair = keyPair();
        GuildCanonicalRequest request = request();
        String signature = GuildSignatures.sign(pair.getPrivate(), request);
        GuildCanonicalRequest other = GuildCanonicalRequest.of(
                "POST",
                "/guild-remote/v1/commissions",
                1_760_000_000L,
                "nonce-1",
                "{\"commission\":\"other\"}".getBytes(StandardCharsets.UTF_8)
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
    void rsaPublicKeyAndFingerprintRoundTrip() throws Exception {
        KeyPair pair = rsaKeyPair();
        String encoded = GuildSignatures.encodePublicKey(pair.getPublic());
        PublicKey parsed = GuildSignatures.parsePublicKey(encoded);

        assertEquals("RSA", parsed.getAlgorithm());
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
    void rsaPrivateKeyPemRoundTrip() throws Exception {
        KeyPair pair = rsaKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        PrivateKey parsed = GuildSignatures.parsePrivateKeyPem(pem);

        assertEquals("RSA", parsed.getAlgorithm());
        assertArrayEquals(pair.getPrivate().getEncoded(), parsed.getEncoded());
        assertTrue(GuildSignatures.verify(
                pair.getPublic(), request(), GuildSignatures.sign(parsed, request())));
    }

    @Test
    void rejectsMalformedInputs() {
        io.github.hanbernate.guild.api.error.GuildException badKey =
                assertThrows(io.github.hanbernate.guild.api.error.GuildException.class,
                        () -> GuildSignatures.parsePublicKey(""));
        assertEquals(io.github.hanbernate.guild.api.error.GuildErrorCode.REQUEST, badKey.code());
        io.github.hanbernate.guild.api.error.GuildException badPem =
                assertThrows(io.github.hanbernate.guild.api.error.GuildException.class,
                        () -> GuildSignatures.parsePrivateKeyPem(" "));
        assertEquals(io.github.hanbernate.guild.api.error.GuildErrorCode.REQUEST, badPem.code());
        io.github.hanbernate.guild.api.error.GuildException badCanonical =
                assertThrows(io.github.hanbernate.guild.api.error.GuildException.class,
                        () -> new GuildCanonicalRequest("GET", "", 1L, "n", "h"));
        assertEquals(io.github.hanbernate.guild.api.error.GuildErrorCode.REQUEST, badCanonical.code());
    }

    @Test
    void singleHeaderTokenRoundTrips() throws Exception {
        KeyPair pair = keyPair();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        GuildAuthToken token = GuildSignatures.issueToken(
                pair.getPrivate(),
                fingerprint,
                "POST",
                "/guild-remote/v1/commissions",
                BODY,
                1_760_000_000L,
                "nonce-1"
        );

        assertTrue(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/commissions",
                BODY,
                300,
                1_760_000_010L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/commissions",
                "other".getBytes(StandardCharsets.UTF_8),
                300,
                1_760_000_010L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(),
                fingerprint,
                token.encode(),
                "POST",
                "/guild-remote/v1/commissions",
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

    @Test
    void rsaTokenRoundTripsWithoutAWireChange() throws Exception {
        KeyPair pair = rsaKeyPair();
        String fingerprint = GuildSignatures.fingerprint(pair.getPublic());
        GuildAuthToken token = GuildSignatures.issueToken(
                pair.getPrivate(), fingerprint, "POST", "/guild-remote/v1/commissions", BODY,
                1_760_000_000L, "nonce-1"
        );

        assertEquals(5, token.encode().split("\\.").length);
        assertTrue(GuildSignatures.verifyToken(
                pair.getPublic(), fingerprint, token.encode(),
                "POST", "/guild-remote/v1/commissions", BODY, 300, 1_760_000_010L
        ));
        assertFalse(GuildSignatures.verifyToken(
                pair.getPublic(), fingerprint, token.encode(),
                "POST", "/guild-remote/v1/commissions", BODY, 300, 1_760_000_301L
        ));
    }

    private static GuildCanonicalRequest request() {
        return GuildCanonicalRequest.of(
                "POST",
                "/guild-remote/v1/commissions",
                1_760_000_000L,
                "nonce-1",
                BODY
        );
    }

    private static KeyPair keyPair() throws Exception {
        return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    }

    private static KeyPair rsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }
}
