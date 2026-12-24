package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.model.CommissionOutcome;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQuery;
import io.github.hanbernate.guild.server.application.orchestrator.CommissionQueryResult;
import io.github.hanbernate.guild.server.domain.model.ArtifactRef;
import io.github.hanbernate.guild.server.domain.model.FileRef;
import io.github.hanbernate.guild.server.domain.model.CommissionProjection;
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
class CommissionQueryServiceTest {

    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private final CommissionQueryService service = new CommissionQueryService(
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void assembleReturnsTheCompleteProjection() {
        CommissionQueryResult result = service.assemble(
                new CommissionQuery(List.of("q-1")),
                List.of(projection()));

        assertEquals(1, result.getCommissions().size());
        assertEquals("working", result.getCommissions().get(0).getSummary());
        assertEquals("Render", result.getCommissions().get(0).getTitle());
        assertEquals(0, result.getCommissions().get(0).getArtifacts().get(0).getFile());
        assertEquals("out", result.getCommissions().get(0).getArtifacts().get(0).getDescription());
        assertEquals(1767225600000L, result.getCommissions().get(0).getCheckedAt());
    }

    @Test
    void assembleMarksMissingIds() {
        CommissionQueryResult result = service.assemble(
                new CommissionQuery(List.of("q-1", "q-missing")),
                List.of(projection()));

        assertEquals(2, result.getCommissions().size());
        assertEquals("q-missing", result.getCommissions().get(1).getCommissionId());
        assertEquals(Boolean.TRUE, result.getCommissions().get(1).getMissing());
        assertEquals("not-found", result.getCommissions().get(1).getCode());
    }

    @Test
    void emptyIdsReturnEmptyResult() {
        CommissionQueryResult result = service.assemble(
                new CommissionQuery(List.of()), List.of());

        assertTrue(result.getCommissions().isEmpty());
    }

    private static CommissionProjection projection() {
        return new CommissionProjection(
                "q-1",
                CommissionStatus.IN_PROGRESS,
                1,
                "working",
                CommissionOutcome.COMPLETED,
                List.of(new ArtifactRef(0, "out")),
                List.of(new FileRef(DIGEST, "out.bin", 3)),
                "Render",
                "render-team",
                "rwxr-x---");
    }
}
