package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.service.CommissionQueryService;
import io.github.hanbernate.guild.server.domain.port.out.CommissionQueryRepository;
import io.github.hanbernate.jsonbom.api.Bom;
import io.github.hanbernate.jsonbom.api.BomAdapter;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Query-side orchestrator. Execution order:
 *
 * <pre>
 * repository (IO, Mono) → service.assemble (pure)
 * </pre>
 *
 * <p>The orchestrator transforms the interface BOM into the upstream BOM for
 * repository column pruning. Response mapping stays in the HTTP adapter, so no
 * jsonbom mapper runs here.</p>
 */
@Component
public class CommissionQueryOrchestrator implements GuildCommissionQueryOrchestrator {

    private final CommissionQueryRepository repository;
    private final CommissionQueryService service;
    private final BomAdapter bomAdapter;

    public CommissionQueryOrchestrator(
            CommissionQueryRepository repository,
            CommissionQueryService service,
            BomAdapter bomAdapter
    ) {
        this.repository = repository;
        this.service = service;
        this.bomAdapter = bomAdapter;
    }

    @Override
    public Mono<CommissionQueryResult> query(
            Mono<CommissionQuery> query,
            Mono<GuildPrincipal> caller
    ) {
        Mono<CommissionQuery> request = query.cache();
        Mono<String> origin = caller.map(GuildPrincipal::nodeId);
        Mono<List<String>> ids = request.map(CommissionQuery::commissionIds);
        // CommissionQuery normalises null/empty to the interface default; the
        // upstream BOM is derived from it before the repository sees it.
        Mono<Bom> upstreamSelection = request.map(CommissionQuery::bom)
                .map(bom -> bomAdapter.transformBom(bom, CommissionQueryResult.class))
                .cache();

        return repository.findByOriginAndCommissionIds(origin, ids, upstreamSelection)
                .zipWith(request, (projections, value) -> service.assemble(value, projections))
                .cache();
    }
}
