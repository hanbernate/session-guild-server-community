package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.service.CommissionQueryService;
import io.github.hanbernate.guild.server.domain.port.out.CommissionQueryRepository;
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
 * Every selection carries commissionId/missing/code/error, so a mapped missing item
 * is already complete; no post-mapping restore step exists.</p>
 */
@Component
public class CommissionQueryOrchestrator implements GuildCommissionQueryOrchestrator {

    private final CommissionQueryRepository repository;
    private final CommissionQueryService service;
    private final JsonBomMapper jsonBomMapper;

    public CommissionQueryOrchestrator(
            CommissionQueryRepository repository,
            CommissionQueryService service,
            JsonBomMapper jsonBomMapper
    ) {
        this.repository = repository;
        this.service = service;
        this.jsonBomMapper = jsonBomMapper;
    }

    @Override
    public Mono<CommissionQueryResult> query(
            Mono<CommissionQuery> query,
            Mono<GuildPrincipal> caller
    ) {
        Mono<CommissionQuery> request = query.cache();
        Mono<String> origin = caller.map(GuildPrincipal::nodeId);
        Mono<List<String>> ids = request.map(CommissionQuery::commissionIds);
        // CommissionQuery normalises null/empty to the full-field default; no branch here.
        Mono<Bom> selection = request.map(CommissionQuery::bom).cache();

        Mono<CommissionQueryResult> full = repository.findByOriginAndCommissionIds(origin, ids, selection)
                .zipWith(request, (projections, value) -> service.assemble(value, projections))
                .cache();

        Mono<CommissionQueryResult> selected = Mono.from(jsonBomMapper.map(
                selection,
                CommissionQueryResult.class,
                Map.of("commissions", full.flatMapMany(result -> Flux.fromIterable(result.getCommissions())))));

        // commissionId/missing/code/error are merged into every selection, so no
        // post-mapping restoration is needed. The mapper always emits one result
        // for a non-empty BOM; an empty mapper would mean the BOM stream itself
        // was empty, so there is no "fall back to the full result" branch here.
        return selected;
    }
}
