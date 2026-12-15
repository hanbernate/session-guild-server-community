package io.github.hanbernate.guild.server.application.orchestrator.event;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.api.model.GuildEventType;
import io.github.hanbernate.guild.server.domain.model.HubInfo;
import io.github.hanbernate.guild.server.domain.model.QuestAcl;
import io.github.hanbernate.guild.server.domain.model.QuestClient;
import io.github.hanbernate.guild.api.model.QuestOutcome;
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
                GuildStreamEvent.QuestAssigned,
                GuildStreamEvent.QuestAppended,
                GuildStreamEvent.QuestResumed,
                GuildStreamEvent.BlobUploaded,
                GuildStreamEvent.QuestReported {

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

    record QuestAssigned(
            String questId,
            WorkspaceKey workspace,
            String title,
            String quest,
            long questValue,
            String groupId,
            QuestAcl access,
            String sandboxPermission,
            QuestClient client,
            HubInfo guild,
            List<FileRef> files
    ) implements GuildStreamEvent {

        public QuestAssigned {
            questId = GuildIds.requireQuestId(questId);
            if (workspace == null) {
                throw new IllegalArgumentException("workspace is required");
            }
            quest = GuildIds.requireNonBlank(quest, "quest");
            if (questValue < 0) {
                throw new IllegalArgumentException("questValue must be >= 0");
            }
            access = access == null ? QuestAcl.default750() : access;
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.QUEST_ASSIGNED.wireValue();
        }
    }

    record QuestAppended(
            String questId,
            String message,
            int round,
            List<FileRef> files
    ) implements GuildStreamEvent {

        public QuestAppended {
            questId = GuildIds.requireQuestId(questId);
            message = GuildIds.requireNonBlank(message, "message");
            if (round < 1) {
                throw new IllegalArgumentException("round must be positive");
            }
            files = files == null ? List.of() : List.copyOf(files);
        }

        @Override
        public String eventName() {
            return GuildEventType.QUEST_APPENDED.wireValue();
        }
    }

    record QuestResumed(String questId) implements GuildStreamEvent {

        public QuestResumed {
            questId = GuildIds.requireQuestId(questId);
        }

        @Override
        public String eventName() {
            return GuildEventType.QUEST_RESUMED.wireValue();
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

    record QuestReported(
            String questId,
            int round,
            QuestOutcome outcome,
            String summary,
            List<ArtifactRef> artifacts,
            List<FileRef> files,
            long reportedAt,
            boolean truncated
    ) implements GuildStreamEvent {

        public QuestReported {
            questId = GuildIds.requireQuestId(questId);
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
            return GuildEventType.QUEST_REPORTED.wireValue();
        }
    }
}
