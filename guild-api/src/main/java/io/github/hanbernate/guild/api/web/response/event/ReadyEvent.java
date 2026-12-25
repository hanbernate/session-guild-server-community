package io.github.hanbernate.guild.api.web.response.event;

import lombok.Getter;
import lombok.Setter;

import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.api.web.response.NodeRef;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * First frame on {@code GET /events}.
 */
@Schema(description = "SSE ready frame")
@Getter
@Setter
public class ReadyEvent implements GuildEvent {

    @Schema(description = "Responding node")
    private NodeRef node;

    @Schema(description = "Free-form node description")
    private String description;

    public ReadyEvent() {
    }

    @Override
    public String eventName() {
        return GuildEventType.READY.wireValue();
    }
}
