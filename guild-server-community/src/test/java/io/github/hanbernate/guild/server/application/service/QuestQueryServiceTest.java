package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.model.QuestOutcome;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQuery;
import io.github.hanbernate.guild.server.application.orchestrator.QuestQueryResult;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.QuestProjection;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure service test: no Spring, no DB, no HTTP, no Mono.
 */
class QuestQueryServiceTest {

    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private final QuestQueryService service = new QuestQueryService(
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void assembleReturnsTheCompleteProjection() {
        QuestQueryResult result = service.assemble(
                new QuestQuery(List.of("q-1")),
                List.of(projection()));

        assertEquals(1, result.getQuests().size());
        assertEquals("working", result.getQuests().get(0).getSummary());
        assertEquals("Render", result.getQuests().get(0).getTitle());
        assertEquals(1767225600000L, result.getQuests().get(0).getCheckedAt());
    }

    @Test
    void assembleMarksMissingIds() {
        QuestQueryResult result = service.assemble(
                new QuestQuery(List.of("q-1", "q-missing")),
                List.of(projection()));

        assertEquals(2, result.getQuests().size());
        assertEquals("q-missing", result.getQuests().get(1).getQuestId());
        assertEquals(Boolean.TRUE, result.getQuests().get(1).getMissing());
        assertEquals("not-found", result.getQuests().get(1).getCode());
    }

    @Test
    void emptyIdsReturnEmptyResult() {
        QuestQueryResult result = service.assemble(
                new QuestQuery(List.of()), List.of());

        assertTrue(result.getQuests().isEmpty());
    }

    private static QuestProjection projection() {
        return new QuestProjection(
                "q-1",
                QuestStatus.IN_PROGRESS,
                1,
                "working",
                QuestOutcome.COMPLETED,
                List.of(new ArtifactRef("/tmp/out.bin", "out", true, 3L, false)),
                List.of(new FileRef(DIGEST, "out.bin", 3)),
                "Render",
                "render-team",
                "rwxr-x---");
    }
}
