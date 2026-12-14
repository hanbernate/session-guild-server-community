package io.github.hanbernate.guild.server.domain.port.out;

import io.github.hanbernate.guild.server.domain.model.QuestProjection;
import io.github.hanbernate.jsonbom.api.Bom;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Query-side repository contract. It is IO, so every input is a signal and the
 * output is a {@link Mono}; callers do not materialise values before calling.
 */
public interface QuestQueryRepository {

    /**
     * @param originNodeId caller node signal; reads are scoped to its quests
     * @param questIds     requested id signal, already bounded and validated
     * @param bom          field selection signal; empty means every column
     */
    Mono<List<QuestProjection>> findByOriginAndQuestIds(
            Mono<String> originNodeId,
            Mono<List<String>> questIds,
            Mono<Bom> bom
    );
}
