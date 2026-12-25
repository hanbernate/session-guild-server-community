package io.github.hanbernate.guild.api.web.response;

import lombok.Getter;
import lombok.Setter;

import io.swagger.v3.oas.annotations.media.Schema;

/** Original delegator as echoed in a commission.assigned event. */
@Schema(description = "Original delegator information")
@Getter
@Setter
public class Client {

    @Schema(description = "Original delegator node id", example = "hub-dev")
    private String nodeId;

    @Schema(description = "Original delegator node name", example = "Dev box")
    private String nodeName;

    @Schema(description = "Free-form delegator description")
    private String description;

    @Schema(description = "Original client session id")
    private String sessionId;

    @Schema(description = "Original client session title")
    private String title;

    public Client() {
    }
}
