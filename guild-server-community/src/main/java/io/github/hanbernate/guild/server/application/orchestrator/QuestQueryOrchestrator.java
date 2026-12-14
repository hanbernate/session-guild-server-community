package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.service.QuestQueryService;
import io.github.hanbernate.guild.server.domain.port.out.QuestQueryRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.JsonBomMapper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * Query-side orchestrator. Execution order:
 *
 * <pre>
 * repository (IO, Mono) → service.assemble (pure) → jsonbom (mapping tool)
 * </pre>
 *
 * <p>jsonbom is a mapping utility, not a business rule, so it belongs to this
 * layer (see reactor-guidelines §6). It is applied reactively — no {@code block}.
 * Every selection carries questId/missing/code/error, so a mapped missing item
 * is already complete; no post-mapping restore step exists.</p>
 */
@Component
public class QuestQueryOrchestrator implements GuildQuestQueryOrchestrator {

    private final QuestQueryRepository repository;
    private final QuestQueryService service;
    private final JsonBomMapper jsonBomMapper;

    public QuestQueryOrchestrator(
            QuestQueryRepository repository,
            QuestQueryService service,
            JsonBomMapper jsonBomMapper
    ) {
        this.repository = repository;
        this.service = service;
        this.jsonBomMapper = jsonBomMapper;
    }

    @Override
    public Mono<QuestQueryResult> query(
            Mono<QuestQuery> query,
            Mono<GuildPrincipal> caller
    ) {
        Mono<QuestQuery> request = query.cache();
        Mono<String> origin = caller.map(GuildPrincipal::nodeId);
        Mono<List<String>> ids = request.map(QuestQuery::questIds);
        // QuestQuery normalises null/empty to the full-field default; no branch here.
        Mono<Bom> selection = request.map(QuestQuery::bom).cache();

        Mono<QuestQueryResult> full = repository.findByOriginAndQuestIds(origin, ids, selection)
                .zipWith(request, (projections, value) -> service.assemble(value, projections))
                .cache();

        Mono<QuestQueryResult> selected = Mono.from(jsonBomMapper.map(
                selection,
                QuestQueryResult.class,
                Map.of("quests", full.flatMapMany(result -> Flux.fromIterable(result.getQuests())))));

        // questId/missing/code/error are merged into every selection, so no
        // post-mapping restoration is needed; only an empty mapper falls back.
        return selected.switchIfEmpty(full);
    }
}
