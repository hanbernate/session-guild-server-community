package io.github.hanbernate.guild.api.web.response.event;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One SSE payload delivered over {@code GET /events}.
 *
 * <p>Uplink is HTTP and downlink is SSE, for both sides of a commission. The
 * initiating node publishes, appends and resumes over HTTP and learns the
 * outcome from {@link CommissionReportedEvent}; the receiving node gets
 * {@link CommissionAssignedEvent}, {@link CommissionAppendedEvent}, {@link CommissionResumedEvent}
 * and {@link BlobUploadedEvent} over SSE and reports back over HTTP
 * ({@code POST /commissions/{commissionId}/report}).</p>
 *
 * <p>The event name is carried separately on the wire; {@link #eventName()}
 * gives the controller the exact name to put in {@code event:}.</p>
 */
@Schema(oneOf = {
        ReadyEvent.class,
        CommissionAssignedEvent.class,
        CommissionAppendedEvent.class,
        CommissionResumedEvent.class,
        BlobUploadedEvent.class,
        CommissionReportedEvent.class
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
