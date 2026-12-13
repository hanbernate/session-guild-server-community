package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Public response of {@code GET /identity}.
 */
@Schema(description = "Public node identity and description")
public class IdentityResponse {

    @Schema(description = "Always true")
    private boolean ok = true;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "This node")
    private NodeRef node;

    @Schema(description = "Authentication mode", allowableValues = {"ed25519", "static"},
            example = "ed25519")
    private String auth = GuildProtocol.AUTH_ED25519;

    @Schema(description = "Free-form node description")
    private String description;

    @Schema(description = "base64url SPKI DER public key")
    private String publicKey;

    @Schema(description = "base64url SHA-256 fingerprint of the SPKI key")
    private String fingerprint;

    public IdentityResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
    }

    public NodeRef getNode() {
        return node;
    }

    public void setNode(NodeRef node) {
        if (node == null) {
            throw new IllegalArgumentException("node must not be null");
        }
        this.node = node;
    }

    public String getAuth() {
        return auth;
    }

    public void setAuth(String auth) {
        this.auth = GuildIds.requireNonBlank(auth, "auth");
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public static IdentityResponse ed25519(
            NodeRef node,
            String description,
            String publicKey,
            String fingerprint
    ) {
        IdentityResponse response = new IdentityResponse();
        response.setNode(node);
        response.setAuth(GuildProtocol.AUTH_ED25519);
        response.setDescription(description);
        response.setPublicKey(publicKey);
        response.setFingerprint(fingerprint);
        return response;
    }
}
