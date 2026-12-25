package io.github.hanbernate.guild.server.application.orchestrator.event;

import io.github.hanbernate.guild.api.ValidationUtils;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.api.model.CommissionOutcome;

import java.util.List;

/**
 * Application-level SSE frame emitted by the event orchestrator.
 *
 * <p>The HTTP adapter maps each variant to the wire {@code GuildEvent}; the
 * orchestrator never touches web DTOs. {@link #id()} is the durable replay
 * cursor, or {@code null} for frames that are not replayable.</p>
 */
public sealed interface GuildStreamEvent
        permits GuildStreamEvent.Ready,
                GuildStreamEvent.CommissionAssigned,
                GuildStreamEvent.CommissionAppended,
                GuildStreamEvent.CommissionResumed,
                GuildStreamEvent.BlobUploaded,
                GuildStreamEvent.CommissionReported {

    String eventName();

    default String id() {
        return null;
    }

    record Ready(String nodeId, String nodeName, String description) implements GuildStreamEvent {

        public Ready {
            nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
            description = ValidationUtils.blankToNull(description);
        }

        @Override
        public String eventName() {
            return GuildEventType.READY.wireValue();
        }
    }

    record CommissionAssigned(
            String commissionId,
            String nodeId,
            String workspaceId,
            String title,
            String commission,
            long commissionValue,
            String groupId,
            CommissionAcl access,
            String sandboxPermission,
            CommissionClient client,
            HubInfo guild,
            List<FileRef> files
    ) implements GuildStreamEvent {

        public CommissionAssigned {
            nodeId = ValidationUtils.requireNodeId(nodeId);
            workspaceId = ValidationUtils.requireWorkspaceId(workspaceId);
            access = access == null ? CommissionAcl.default750() : access;
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_ASSIGNED.wireValue();
        }
    }

    record CommissionAppended(
            String commissionId,
            String message,
            int round,
            List<FileRef> files
    ) implements GuildStreamEvent {

        public CommissionAppended {
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_APPENDED.wireValue();
        }
    }

    record CommissionResumed(String commissionId) implements GuildStreamEvent {

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_RESUMED.wireValue();
        }
    }

    record BlobUploaded(String digest, String name, long bytes) implements GuildStreamEvent {

        public BlobUploaded {
        }

        @Override
        public String eventName() {
            return GuildEventType.BLOB_UPLOADED.wireValue();
        }
    }

    record CommissionReported(
            String commissionId,
            int round,
            CommissionOutcome outcome,
            String summary,
            List<ArtifactRef> artifacts,
            List<FileRef> files,
            long reportedAt,
            boolean truncated
    ) implements GuildStreamEvent {

        public CommissionReported {
            summary = summary == null ? "" : summary;
            artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_REPORTED.wireValue();
        }
    }
}
