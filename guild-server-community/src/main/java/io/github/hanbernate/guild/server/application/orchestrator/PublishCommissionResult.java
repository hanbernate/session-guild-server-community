package io.github.hanbernate.guild.server.application.orchestrator;

import java.util.List;

/** Result of a publish command; the adapter turns it into the wire response. */
public record PublishCommissionResult(
        String commissionId,
        boolean duplicate,
        List<String> notes,
        String originNodeId,
        String targetNodeId
) {

    public PublishCommissionResult {
        notes = notes == null ? List.of() : List.copyOf(notes);
    }
}
