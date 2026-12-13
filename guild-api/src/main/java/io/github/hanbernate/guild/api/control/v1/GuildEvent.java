package io.github.hanbernate.guild.api.control.v1;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One SSE payload. The event name is carried separately on the wire; this
 * method gives the controller the exact name to put in {@code event:}.
 */
@Schema(oneOf = {ReadyEvent.class, QuestReportedEvent.class})
public sealed interface GuildEvent permits ReadyEvent, QuestReportedEvent {

    String eventName();
}
