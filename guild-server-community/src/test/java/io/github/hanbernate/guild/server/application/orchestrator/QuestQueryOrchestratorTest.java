package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.QuestStatus;
import io.github.hanbernate.guild.server.application.service.QuestQueryService;
import io.github.hanbernate.guild.server.domain.model.QuestProjection;
import io.github.hanbernate.guild.server.domain.port.out.QuestQueryRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** jsonbom mapping happens in the orchestrator, reactively (no block in production). */
class QuestQueryOrchestratorTest {

    private final QuestQueryOrchestrator orchestrator = new QuestQueryOrchestrator(
            new StubRepository(),
            new QuestQueryService(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)),
            new ReactorJsonBomMapper());

    @Test
    void emptyBomIsNormalisedToTheDefaultAndReturnsTheFullResult() {
        QuestQueryResult result = orchestrator.query(
                Mono.just(new QuestQuery(List.of("q-1"), new Bom())),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("working", result.getQuests().get(0).getSummary());
        assertEquals("Render", result.getQuests().get(0).getTitle());
        assertEquals(QuestStatus.IN_PROGRESS, result.getQuests().get(0).getStatus());
    }

    @Test
    void defaultBomReturnsTheFullResult() {
        QuestQueryResult result = orchestrator.query(
                Mono.just(new QuestQuery(List.of("q-1"))),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("working", result.getQuests().get(0).getSummary());
        assertEquals("Render", result.getQuests().get(0).getTitle());
    }

    @Test
    void bomSelectsFieldsInTheOrchestrator() {
        Bom root = questBom();
        root.getBom("quests").put("status", BomOrValue.EMPTY);

        QuestQuery query = new QuestQuery(List.of("q-1"), root);
        assertTrue(query.bom().get("quests").bom().containsKey("missing"));

        QuestQueryResult result = orchestrator.query(
                Mono.just(query),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("q-1", result.getQuests().get(0).getQuestId());
        assertEquals(QuestStatus.IN_PROGRESS, result.getQuests().get(0).getStatus());
        assertNull(result.getQuests().get(0).getSummary());
        assertNull(result.getQuests().get(0).getTitle());
    }

    @Test
    void missingMarkerSurvivesTheSelection() {
        QuestQueryResult result = orchestrator.query(
                Mono.just(new QuestQuery(List.of("q-1", "q-missing"), questBom())),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals(Boolean.TRUE, result.getQuests().get(1).getMissing());
        assertEquals("q-missing", result.getQuests().get(1).getQuestId());
    }

    private static Bom questBom() {
        Bom quests = new Bom();
        quests.put("questId", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("quests", new BomOrValue(null, quests));
        return root;
    }

    private static final class StubRepository implements QuestQueryRepository {

        @Override
        public Mono<List<QuestProjection>> findByOriginAndQuestIds(
                Mono<String> originNodeId,
                Mono<List<String>> questIds,
                Mono<Bom> bom
        ) {
            return Mono.just(List.of(new QuestProjection(
                    "q-1",
                    QuestStatus.IN_PROGRESS,
                    1,
                    "working",
                    null,
                    List.of(),
                    List.of(),
                    "Render",
                    "render-team",
                    "rwxr-x---")));
        }
    }
}
