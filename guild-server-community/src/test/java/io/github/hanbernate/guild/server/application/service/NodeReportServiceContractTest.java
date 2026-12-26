package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.NodeReportResult;
import io.github.hanbernate.guild.server.application.orchestrator.ReportNodeCommand;
import io.github.hanbernate.guild.server.domain.model.NodeSnapshot;
import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract of the pure {@code POST /node} validator: the signed principal is
 * authoritative, a body that reports under a different identity is rejected as
 * a request failure (400 {@code request} on the wire), and a matching report
 * becomes the normalized full-replacement snapshot.
 */
class NodeReportServiceContractTest {

    private static final GuildPrincipal CALLER = new GuildPrincipal("hub-dev", "Dev box");

    private static NodeReportService service() {
        return ServiceImplementations.require(NodeReportService.class);
    }

    @Test
    void bodyNodeIdMustMatchTheSignedPrincipal() {
        NodeReportService service = service();
        ReportNodeCommand underAnotherIdentity = new ReportNodeCommand(
                "other", "Other box", "", List.of());

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validate(underAnotherIdentity, CALLER));

        assertEquals(GuildErrorCode.REQUEST, failure.code());
    }

    @Test
    void aMatchingReportBecomesTheNormalizedSnapshot() {
        NodeWorkspace workspace = new NodeWorkspace(
                "abc", "Render pipeline", "video", Instant.ofEpochMilli(1798000000000L));
        ReportNodeCommand command = new ReportNodeCommand(
                "hub-dev", "  Dev box  ", null, List.of(workspace));

        NodeSnapshot snapshot = service().validate(command, CALLER);

        assertEquals("hub-dev", snapshot.nodeId());
        assertEquals("Dev box", snapshot.name());
        assertEquals("", snapshot.description());
        assertEquals(1, snapshot.workspaces().size());
        assertEquals(workspace, snapshot.workspaces().get(0));
        assertEquals(Instant.ofEpochMilli(1798000000000L),
                snapshot.workspaces().get(0).descriptionUpdatedAt());
    }

    @Test
    void theSnapshotKeepsTheWholeWorkspaceListForReplacement() {
        NodeWorkspace first = new NodeWorkspace("abc", "Render", "", null);
        NodeWorkspace second = new NodeWorkspace("def", "Audio", "", null);

        NodeSnapshot withTwo = service().validate(
                new ReportNodeCommand("hub-dev", "Dev box", "d", List.of(first, second)),
                CALLER);
        assertEquals(2, withTwo.workspaces().size());

        // An empty list is a legal full snapshot: the node exposes nothing.
        NodeSnapshot cleared = service().validate(
                new ReportNodeCommand("hub-dev", "Dev box", "d", List.of()), CALLER);
        assertTrue(cleared.workspaces().isEmpty());
        assertEquals("hub-dev", cleared.nodeId());
    }

    @Test
    void theCallerIdentityIsNeverTakenFromTheBody() {
        NodeReportService service = service();
        // Same body, different signed caller: the principal decides.
        ReportNodeCommand command = new ReportNodeCommand(
                "hub-dev", "Dev box", "", List.of());
        GuildPrincipal otherNode = new GuildPrincipal("other", "Other box");

        GuildException failure = assertThrows(GuildException.class,
                () -> service.validate(command, otherNode));
        assertEquals(GuildErrorCode.REQUEST, failure.code());
    }

    // ------------------------------------------------------- plan() branches

    @Test
    void planNormalizesTheSnapshotAndAssemblesTheResponse() {
        NodeReportService service = service();
        Instant now = Instant.parse("2026-12-26T10:00:00Z");
        ReportNodeCommand command = new ReportNodeCommand(
                "hub-dev", "  Dev box  ", null,
                List.of(new NodeWorkspace("abc", null, null, null)));

        NodeReportPlan plan = service.plan(command, CALLER, now);

        NodeSnapshot snapshot = plan.snapshot();
        assertEquals("hub-dev", snapshot.nodeId());
        assertEquals("Dev box", snapshot.name(), "the display name is trimmed");
        assertEquals("", snapshot.description(), "a null description becomes empty");
        assertEquals(1, snapshot.workspaces().size());
        assertEquals("abc", snapshot.workspaces().get(0).workspaceId());

        NodeReportResult result = plan.result();
        assertEquals("hub-dev", result.nodeId());
        assertEquals(1, result.workspaceCount());
        assertEquals(now, result.updatedAt(),
                "the response timestamp comes from the injected instant, not the system clock");
    }

    @Test
    void planOfAnEmptySnapshotCountsZeroWorkspacesAndKeepsTheDescription() {
        NodeReportService service = service();
        Instant now = Instant.parse("2026-12-26T10:00:00Z");

        NodeReportPlan plan = service.plan(
                new ReportNodeCommand("hub-dev", "Dev box", "dev workstation", List.of()),
                CALLER, now);

        assertTrue(plan.snapshot().workspaces().isEmpty(),
                "an empty list is a full replacement snapshot");
        assertEquals("dev workstation", plan.snapshot().description(),
                "a provided description is preserved");
        assertEquals(0, plan.result().workspaceCount());
        assertEquals("hub-dev", plan.result().nodeId());
        assertEquals(now, plan.result().updatedAt());
    }

    @Test
    void planRejectsABodyIdentityThatDiffersFromTheSignedCaller() {
        NodeReportService service = service();
        Instant now = Instant.parse("2026-12-26T10:00:00Z");

        GuildException failure = assertThrows(GuildException.class, () -> service.plan(
                new ReportNodeCommand("other", "Other box", "", List.of()), CALLER, now));

        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertEquals(400, failure.code().httpStatus());
    }

    @Test
    void planAndValidateNormalizeTheSameSnapshot() {
        NodeReportService service = service();
        Instant now = Instant.parse("2026-12-26T10:00:00Z");
        ReportNodeCommand command = new ReportNodeCommand(
                "hub-dev", " Dev box ", null,
                List.of(new NodeWorkspace("abc", "Render", "video", null)));

        NodeReportPlan plan = service.plan(command, CALLER, now);
        NodeSnapshot validated = service.validate(command, CALLER);

        assertEquals(validated.nodeId(), plan.snapshot().nodeId());
        assertEquals(validated.name(), plan.snapshot().name());
        assertEquals(validated.description(), plan.snapshot().description());
        assertEquals(validated.workspaces(), plan.snapshot().workspaces(),
                "plan() is validate() plus the response assembly");
    }

    // ------------------------------------------------- snapshot record bounds

    @Test
    void nodeSnapshotRejectsInvalidValues() {
        assertRequestFailure(() -> new NodeSnapshot("bad node", "Box", "", List.of()));
        assertRequestFailure(() -> new NodeSnapshot("winbox/abc", "Box", "", List.of()));
        assertRequestFailure(() -> new NodeSnapshot("hub-dev", "  ", "", List.of()));
        // 200 / 2048 mirror the wire limits declared on NodeReportRequest.
        assertRequestFailure(() -> new NodeSnapshot(
                "hub-dev", "x".repeat(201), "", List.of()));
        assertRequestFailure(() -> new NodeSnapshot(
                "hub-dev", "Box", "d".repeat(2049), List.of()));

        NodeSnapshot valid = new NodeSnapshot("hub-dev", "Box", "d", List.of());
        assertEquals("hub-dev", valid.nodeId());
        assertEquals("Box", valid.name());
    }

    @Test
    void nodeWorkspaceRejectsInvalidValues() {
        assertRequestFailure(() -> new NodeWorkspace("bad id", "t", "", null));
        assertRequestFailure(() -> new NodeWorkspace("winbox/abc", "t", "", null));
        // the internal primary key is optional but must be a positive id
        assertRequestFailure(() -> new NodeWorkspace(0L, "abc", "t", "", null));
        assertRequestFailure(() -> new NodeWorkspace(-1L, "abc", "t", "", null));
        assertEquals(7L, new NodeWorkspace(7L, "abc", "t", "", null).id());
        assertRequestFailure(() -> new NodeWorkspace(
                "abc", "t".repeat(201), "", null));
        assertRequestFailure(() -> new NodeWorkspace(
                "abc", "t", "d".repeat(2049), null));
    }

    @Test
    void snapshotRecordsNormalizeNullsAndKeepNullTimestamps() {
        NodeSnapshot snapshot = new NodeSnapshot("hub-dev", "  Box  ", null, null);
        assertEquals("Box", snapshot.name(), "the name is trimmed");
        assertEquals("", snapshot.description(), "a null description becomes empty");
        assertTrue(snapshot.workspaces().isEmpty(), "a null snapshot exposes nothing");

        NodeWorkspace workspace = new NodeWorkspace("abc", null, null, null);
        assertTrue(workspace.id() == null,
                "a newly reported row carries no internal primary key");
        assertEquals("", workspace.title(), "a null title becomes empty");
        assertEquals("", workspace.description(), "a null description becomes empty");
        assertTrue(workspace.descriptionUpdatedAt() == null,
                "a missing description timestamp stays null");
    }

    private static void assertRequestFailure(Runnable construction) {
        GuildException failure = assertThrows(GuildException.class, construction::run);
        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertEquals(400, failure.code().httpStatus());
    }
}
