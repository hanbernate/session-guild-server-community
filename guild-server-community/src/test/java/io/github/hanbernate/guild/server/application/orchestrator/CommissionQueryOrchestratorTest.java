package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.api.model.CommissionStatus;
import io.github.hanbernate.guild.server.application.service.CommissionQueryService;
import io.github.hanbernate.guild.server.domain.model.CommissionProjection;
import io.github.hanbernate.guild.server.domain.port.out.CommissionQueryRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomOrValue;
import io.github.hanbernate.jsonbom.jackson.Jackson3Deserializer;
import io.github.hanbernate.jsonbom.spring.ReactorJsonBomMapper;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** jsonbom mapping happens in the orchestrator, reactively (no block in production). */
class CommissionQueryOrchestratorTest {

    private final CommissionQueryOrchestrator orchestrator = new CommissionQueryOrchestrator(
            new StubRepository(),
            new CommissionQueryService(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)),
            new ReactorJsonBomMapper());

    @Test
    void emptyBomIsNormalisedToTheDefaultAndReturnsTheFullResult() {
        CommissionQueryResult result = orchestrator.query(
                Mono.just(new CommissionQuery(List.of("q-1"), new Bom())),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("working", result.getCommissions().get(0).getSummary());
        assertEquals("Render", result.getCommissions().get(0).getTitle());
        assertEquals(CommissionStatus.IN_PROGRESS, result.getCommissions().get(0).getStatus());
        assertEquals("render-team", result.getCommissions().get(0).getGroup());
    }

    @Test
    void defaultBomReturnsTheFullResult() {
        CommissionQueryResult result = orchestrator.query(
                Mono.just(new CommissionQuery(List.of("q-1"))),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("working", result.getCommissions().get(0).getSummary());
        assertEquals("Render", result.getCommissions().get(0).getTitle());
        assertEquals("render-team", result.getCommissions().get(0).getGroup());
    }

    @Test
    void jsonBomFieldNamesMapThroughTheResponseModel() throws Exception {
        JsonMapper mapper = JsonMapper.builder()
                .addModule(new SimpleModule().addDeserializer(Bom.class, new Jackson3Deserializer()))
                .build();
        Bom root = mapper.readValue("""
                {"commissions":{"commissionId":"","group":""}}
                """, Bom.class);

        CommissionQueryResult result = orchestrator.query(
                Mono.just(new CommissionQuery(List.of("q-1"), root)),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("q-1", result.getCommissions().get(0).getCommissionId());
        assertEquals("render-team", result.getCommissions().get(0).getGroup());
        assertNull(result.getCommissions().get(0).getSummary());
    }

    @Test
    void controlFieldsCannotBeReplacedByANestedBom() {
        Bom nested = new Bom();
        nested.put("unexpected", BomOrValue.EMPTY);
        Bom commissions = new Bom();
        commissions.put("commissionId", new BomOrValue(null, nested));
        Bom root = new Bom();
        root.put("commissions", new BomOrValue(null, commissions));

        CommissionQuery query = new CommissionQuery(List.of("q-1"), root);

        assertEquals(BomOrValue.EMPTY, query.bom().get("commissions").bom().get("commissionId"));
        CommissionQueryResult result = orchestrator.query(
                Mono.just(query),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();
        assertTrue(result != null);
        assertEquals("q-1", result.getCommissions().get(0).getCommissionId());
    }

    @Test
    void bomSelectsFieldsInTheOrchestrator() {
        Bom root = commissionBom();
        root.getBom("commissions").put("status", BomOrValue.EMPTY);

        CommissionQuery query = new CommissionQuery(List.of("q-1"), root);
        assertTrue(query.bom().get("commissions").bom().containsKey("missing"));

        CommissionQueryResult result = orchestrator.query(
                Mono.just(query),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals("q-1", result.getCommissions().get(0).getCommissionId());
        assertEquals(CommissionStatus.IN_PROGRESS, result.getCommissions().get(0).getStatus());
        assertNull(result.getCommissions().get(0).getSummary());
        assertNull(result.getCommissions().get(0).getTitle());
        assertNull(result.getCommissions().get(0).getGroup());
    }

    @Test
    void missingMarkerSurvivesTheSelection() {
        CommissionQueryResult result = orchestrator.query(
                Mono.just(new CommissionQuery(List.of("q-1", "q-missing"), commissionBom())),
                Mono.just(new GuildPrincipal("hub", "Hub"))).block();

        assertTrue(result != null);
        assertEquals(Boolean.TRUE, result.getCommissions().get(1).getMissing());
        assertEquals("q-missing", result.getCommissions().get(1).getCommissionId());
    }

    private static Bom commissionBom() {
        Bom commissions = new Bom();
        commissions.put("commissionId", BomOrValue.EMPTY);
        Bom root = new Bom();
        root.put("commissions", new BomOrValue(null, commissions));
        return root;
    }

    private static final class StubRepository implements CommissionQueryRepository {

        @Override
        public Mono<List<CommissionProjection>> findByOriginAndCommissionIds(
                Mono<String> originNodeId,
                Mono<List<String>> commissionIds,
                Mono<Bom> bom
        ) {
            return Mono.just(List.of(new CommissionProjection(
                    "q-1",
                    CommissionStatus.IN_PROGRESS,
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
