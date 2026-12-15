package io.github.hanbernate.guild.api.web.request;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The original delegator: the node, session and display data that asked for
 * the commission. The Guild Server fills the node fields from the authenticated principal;
 * the target uses them for display and audit, never for authentication.
 */
@Schema(description = "Original delegator information")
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

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId == null || nodeId.isBlank() ? null : GuildIds.requireNodeId(nodeId);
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

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = GuildIds.blankToNull(sessionId);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = GuildIds.blankToNull(title);
    }
}
