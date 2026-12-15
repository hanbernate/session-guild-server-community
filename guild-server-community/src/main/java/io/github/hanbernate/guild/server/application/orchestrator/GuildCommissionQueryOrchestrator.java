package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Read side of the commission CQRS split: a query object in, a result object out.
 *
 * <p>The implementation reads projections only and must not mutate ledger
 * state. jsonbom field selection is a transport concern and stays in the HTTP
 * adapter.</p>
 */
public interface GuildCommissionQueryOrchestrator {

    Mono<CommissionQueryResult> query(
            Mono<CommissionQuery> query,
            Mono<GuildPrincipal> caller
    );
}
