package io.github.hanbernate.guild.server.application.service;

import io.github.hanbernate.guild.server.domain.model.NodeWorkspace;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure diff contract of {@code WorkspaceSnapshotService.plan(current, snapshot)}:
 * the authoritative report snapshot is compared against the stored rows and
 * only the rows that actually change are planned. Stored rows carry their
 * internal primary key, so {@code deleteIds} are internal {@code Long} ids —
 * never the natural key — while newly reported rows carry no id and the
 * service never fabricates one. No IO, no Mono; the implementation is
 * discovered from the interface, never by class name.
 */
class WorkspaceSnapshotServiceContractTest {

    private static final Instant T0 = Instant.parse("2026-12-19T08:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-18T08:00:00Z");

    private static WorkspaceSnapshotService service() {
        return ServiceImplementations.require(WorkspaceSnapshotService.class);
    }

    @Test
    void rowsTheSnapshotAddsBecomeInserts() {
        WorkspaceSyncPlan plan = service().plan(
                List.of(),
                List.of(workspace("abc", "Render pipeline", "video", T0),
                        workspace("def", "Audio desk", "", T1)));

        assertEquals(2, plan.inserts().size());
        assertEquals(Set.of("abc", "def"), ids(plan.inserts()));
        assertTrue(plan.inserts().stream().allMatch(row -> row.id() == null),
                "reported rows carry no internal id and the service never invents one");
        assertTrue(plan.updates().isEmpty());
        assertTrue(plan.deleteIds().isEmpty());
    }

    @Test
    void rowsWhoseContentChangedBecomeUpdates() {
        WorkspaceSyncPlan plan = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", T0)),
                List.of(workspace("abc", "Renamed pipeline", "video", T1)));

        assertEquals(1, plan.updates().size());
        assertEquals("abc", plan.updates().get(0).workspaceId());
        assertEquals("Renamed pipeline", plan.updates().get(0).title());
        assertEquals(T1, plan.updates().get(0).descriptionUpdatedAt());
        assertTrue(plan.inserts().isEmpty());
        assertTrue(plan.deleteIds().isEmpty());
    }

    @Test
    void rowsMissingFromTheSnapshotAreDeleted() {
        WorkspaceSyncPlan plan = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", T0),
                        stored(22L, "def", "Audio desk", "", T1)),
                List.of(workspace("abc", "Render pipeline", "video", T0)));

        assertEquals(Set.of(22L), new HashSet<>(plan.deleteIds()),
                "deletes target the internal primary key, never the natural key");
        assertTrue(plan.inserts().isEmpty(), "the surviving row does not move");
        assertTrue(plan.updates().isEmpty(), "the surviving row does not move");
    }

    @Test
    void identicalContentPlansNothingAtAll() {
        WorkspaceSyncPlan plan = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", T0)),
                List.of(workspace("abc", "Render pipeline", "video", T0)));

        assertTrue(plan.inserts().isEmpty());
        assertTrue(plan.updates().isEmpty());
        assertTrue(plan.deleteIds().isEmpty());
    }

    @Test
    void anEmptySnapshotDeletesEveryStoredRow() {
        WorkspaceSyncPlan plan = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", T0),
                        stored(22L, "def", "Audio desk", "", T1)),
                List.of());

        assertEquals(Set.of(11L, 22L), new HashSet<>(plan.deleteIds()));
        assertTrue(plan.inserts().isEmpty());
        assertTrue(plan.updates().isEmpty());
    }

    @Test
    void timestampsAreAlignedToTheStoredPrecision() {
        // The store keeps microsecond timestamps; a snapshot difference below
        // that precision is the same content and plans nothing.
        Instant stored = Instant.parse("2026-12-19T08:00:00Z");
        Instant withSubPrecisionNoise = stored.plusNanos(999);

        WorkspaceSyncPlan subPrecision = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", stored)),
                List.of(workspace("abc", "Render pipeline", "video", withSubPrecisionNoise)));
        assertTrue(subPrecision.updates().isEmpty(),
                "sub-precision timestamp noise is the same stored value");
        assertTrue(subPrecision.inserts().isEmpty());
        assertTrue(subPrecision.deleteIds().isEmpty());

        // A real timestamp change is still a change.
        WorkspaceSyncPlan realChange = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", stored)),
                List.of(workspace("abc", "Render pipeline", "video", stored.plusSeconds(1))));
        assertEquals(1, realChange.updates().size());
        assertEquals(stored.plusSeconds(1),
                realChange.updates().get(0).descriptionUpdatedAt());
    }

    @Test
    void duplicateSnapshotIdsAreDeduplicated() {
        NodeWorkspace first = workspace("abc", "Render pipeline", "video", T0);
        NodeWorkspace duplicate = workspace("abc", "Render pipeline", "video", T0);

        WorkspaceSyncPlan fromEmpty = service().plan(
                List.of(), List.of(first, duplicate));
        assertEquals(1, fromEmpty.inserts().size(),
                "one id plans one row even when the snapshot repeats it");
        assertTrue(fromEmpty.updates().isEmpty());

        WorkspaceSyncPlan againstStored = service().plan(
                List.of(stored(11L, "abc", "Render pipeline", "video", T0)),
                List.of(first, duplicate));
        assertTrue(againstStored.inserts().isEmpty());
        assertTrue(againstStored.updates().isEmpty());
        assertTrue(againstStored.deleteIds().isEmpty());
    }

    // -------------------------------------------------------------- helpers

    private static NodeWorkspace workspace(
            String id, String title, String description, Instant descriptionUpdatedAt) {
        return new NodeWorkspace(id, title, description, descriptionUpdatedAt);
    }

    /** A row as stored: it carries its internal primary key. */
    private static NodeWorkspace stored(
            long internalId, String id, String title, String description,
            Instant descriptionUpdatedAt) {
        return new NodeWorkspace(internalId, id, title, description, descriptionUpdatedAt);
    }

    private static Set<String> ids(List<NodeWorkspace> rows) {
        Set<String> ids = new HashSet<>();
        for (NodeWorkspace row : rows) {
            ids.add(row.workspaceId());
        }
        return ids;
    }
}
