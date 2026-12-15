package io.github.hanbernate.guild.server.domain.port.out;

import io.github.hanbernate.guild.server.domain.model.CommissionProjection;
import io.github.hanbernate.jsonbom.api.Bom;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Query-side repository contract. It is IO, so every input is a signal and the
 * output is a {@link Mono}; callers do not materialise values before calling.
 */
public interface CommissionQueryRepository {

    /**
     * @param originNodeId caller node signal; reads are scoped to its commissions
     * @param commissionIds     requested id signal, already bounded and validated
     * @param bom          field selection signal; empty means every column
     */
    Mono<List<CommissionProjection>> findByOriginAndCommissionIds(
            Mono<String> originNodeId,
            Mono<List<String>> commissionIds,
            Mono<Bom> bom
    );
}
