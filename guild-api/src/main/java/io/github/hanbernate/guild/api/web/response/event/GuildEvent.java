package io.github.hanbernate.guild.api.web.response.event;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One SSE payload delivered over {@code GET /events}.
 *
 * <p>Uplink is HTTP and downlink is SSE, for both sides of a quest. The
 * initiating node publishes, appends and resumes over HTTP and learns the
 * outcome from {@link QuestReportedEvent}; the receiving node gets
 * {@link QuestAssignedEvent}, {@link QuestAppendedEvent}, {@link QuestResumedEvent}
 * and {@link BlobUploadedEvent} over SSE and reports back over HTTP
 * ({@code POST /quests/{questId}/report}).</p>
 *
 * <p>The event name is carried separately on the wire; {@link #eventName()}
 * gives the controller the exact name to put in {@code event:}.</p>
 */
@Schema(oneOf = {
        ReadyEvent.class,
        QuestAssignedEvent.class,
        QuestAppendedEvent.class,
        QuestResumedEvent.class,
        BlobUploadedEvent.class,
        QuestReportedEvent.class
})
public interface GuildEvent {

    String eventName();

    /**
     * Durable sequence for the SSE {@code id:} field, or {@code null} when the
     * event is not replayable. Not a bean getter, so it is never serialized
     * into {@code data:}.
     */
    default String id() {
        return null;
    }
}
