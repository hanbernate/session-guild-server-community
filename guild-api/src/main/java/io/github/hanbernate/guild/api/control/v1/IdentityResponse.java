package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

/**
 * Public response of {@code GET /identity}.
 */
@Schema(description = "Public node identity and advertised capabilities")
public record IdentityResponse(
        @Schema(description = "Always true") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "This node") NodeRef node,
        @Schema(description = "Authentication mode", allowableValues = {"ed25519", "static"}, example = "ed25519")
        String auth,
        @Schema(description = "Capabilities") Capabilities capabilities,
        @Schema(description = "base64url SPKI DER public key") String publicKey,
        @Schema(description = "base64url SHA-256 fingerprint of the SPKI key") String fingerprint
) {

    public IdentityResponse {
        Objects.requireNonNull(node, "node");
        auth = GuildIds.requireNonBlank(auth, "auth");
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
    }

    public static IdentityResponse ed25519(
            NodeRef node,
            Capabilities capabilities,
            String publicKey,
            String fingerprint
    ) {
        return new IdentityResponse(
                true,
                GuildProtocol.VERSION,
                node,
                GuildProtocol.AUTH_ED25519,
                capabilities,
                publicKey,
                fingerprint
        );
    }
}
