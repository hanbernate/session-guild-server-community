package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The Guild Server that relayed the commission.
 *
 * <p>This is echoed in a commission.assigned event; it is not supplied by a
 * client and therefore carries no request validation.</p>
 */
@Schema(description = "Guild server information")
@Getter
@Setter
public class GuildInfo {

    @Schema(description = "Guild server node id", example = "guild-hub")
    private String nodeId;

    @Schema(description = "Guild server node name", example = "Community Guild")
    private String nodeName;

    @Schema(description = "Free-form guild description")
    private String description;

    public GuildInfo() {
    }
}
