package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One node trusted by the requesting node.
 *
 * <p>The public key is published by the node itself during registration, so a
 * caller can verify a direct response or display the peer from this response
 * without a second lookup. Which nodes appear here is decided by the hub after
 * authenticating the caller.</p>
 */
@Schema(description = "A node trusted by the requesting node")
public class TrustedNode {

    @Schema(description = "Registered node id", example = "winbox")
    private String id;

    @Schema(description = "Human-readable node name", example = "Render box")
    private String name;

    @Schema(description = "Free-form node description")
    private String description;

    @Schema(description = "base64url SPKI DER public key")
    private String publicKey;

    @Schema(description = "base64url SHA-256 fingerprint of the SPKI key")
    private String fingerprint;

    public TrustedNode() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = GuildIds.requireNodeId(id);
    }

    public String getName() {
        return name == null || name.isBlank() ? id : name;
    }

    public void setName(String name) {
        this.name = name;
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
        this.publicKey = GuildIds.requireNonBlank(publicKey, "publicKey");
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = GuildIds.requireNonBlank(fingerprint, "fingerprint");
    }
}
