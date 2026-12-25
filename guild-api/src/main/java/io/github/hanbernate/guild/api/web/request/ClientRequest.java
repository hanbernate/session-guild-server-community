package io.github.hanbernate.guild.api.web.request;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

/**
 * The original delegator supplied with a publish request. The Guild Server
 * overwrites the node identity from the authenticated principal.
 */
@Schema(description = "Original delegator information")
@Getter
@Setter
public class ClientRequest {

    @Pattern(regexp = "^\\s*$|" + ValidationUtils.NODE_ID_PATTERN, message = "nodeId has invalid syntax")
    @Schema(description = "Original delegator node id; informational only", example = "hub-dev")
    private String nodeId;

    @Schema(description = "Original delegator node name", example = "Dev box")
    private String nodeName;

    @Schema(description = "Free-form delegator description")
    private String description;

    @Schema(description = "Original client session id")
    private String sessionId;

    @Schema(description = "Original client session title")
    private String title;

    public ClientRequest() {
    }
}
