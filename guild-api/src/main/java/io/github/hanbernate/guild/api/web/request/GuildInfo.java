package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The guild server that relayed the quest. On the wire to a worker this is the
 * hub: the target stores report blobs under this node's peer namespace, and
 * {@code publicKey}/{@code fingerprint} let it verify the hub directly.
 */
@Schema(description = "Guild server information")
public class GuildInfo {

    @Schema(description = "Guild server node id", example = "guild-hub")
    private String nodeId;

    @Schema(description = "Guild server node name", example = "Community Guild")
    private String nodeName;

    @Schema(description = "Free-form guild description")
    private String description;

    @Schema(description = "base64url SPKI DER public key")
    private String publicKey;

    @Schema(description = "base64url SHA-256 fingerprint of the SPKI key")
    private String fingerprint;

    public GuildInfo() {
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = GuildIds.requireNodeId(nodeId);
    }

    public String getNodeName() {
        return nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = GuildIds.blankToNull(nodeName);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = GuildIds.blankToNull(description);
    }

    public String getPublicKey() {
        return publicKey;
    }

    public void setPublicKey(String publicKey) {
        this.publicKey = GuildIds.blankToNull(publicKey);
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = GuildIds.blankToNull(fingerprint);
    }
}
