package io.github.hanbernate.guild.server.application.orchestrator.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import io.github.hanbernate.guild.server.domain.model.CommissionAcl;
import io.github.hanbernate.guild.server.domain.model.CommissionClient;
import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.model.WorkspaceKey;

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
            nodeId = GuildIds.requireNodeId(nodeId);
            nodeName = nodeName == null || nodeName.isBlank() ? nodeId : nodeName;
            description = GuildIds.blankToNull(description);
        }

        @Override
        public String eventName() {
            return GuildEventType.READY.wireValue();
        }
    }

    record CommissionAssigned(
            String commissionId,
            WorkspaceKey workspace,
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
            commissionId = GuildIds.requireCommissionId(commissionId);
            if (workspace == null) {
                throw new IllegalArgumentException("workspace is required");
            }
            commission = GuildIds.requireNonBlank(commission, "commission");
            if (commissionValue < 0) {
                throw new IllegalArgumentException("commissionValue must be >= 0");
            }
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
            commissionId = GuildIds.requireCommissionId(commissionId);
            message = GuildIds.requireNonBlank(message, "message");
            if (round < 1) {
                throw new IllegalArgumentException("round must be positive");
            }
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_APPENDED.wireValue();
        }
    }

    record CommissionResumed(String commissionId) implements GuildStreamEvent {

        public CommissionResumed {
            commissionId = GuildIds.requireCommissionId(commissionId);
        }

        @Override
        public String eventName() {
            return GuildEventType.COMMISSION_RESUMED.wireValue();
        }
    }

    record BlobUploaded(String digest, String name, long bytes) implements GuildStreamEvent {

        public BlobUploaded {
            digest = GuildIds.requireDigest(digest);
            name = GuildIds.requireNonBlank(name, "name");
            if (bytes < 0) {
                throw new IllegalArgumentException("bytes must not be negative");
            }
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
            commissionId = GuildIds.requireCommissionId(commissionId);
            if (round < 1) {
                throw new IllegalArgumentException("round must be positive");
            }
            if (outcome == null) {
                throw new IllegalArgumentException("outcome is required");
            }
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
