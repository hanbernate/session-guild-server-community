package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.request.QuestsQueryRequest;
import io.github.hanbernate.guild.api.web.response.QuestsQueryResponse;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.request.ReportQuestRequest;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Quest lifecycle orchestration: idempotent publish, query, append and resume.
 * There is deliberately no cancel: the plugin exposes no cancel tool, and a
 * quest ends by reporting completed or declined. The implementation owns relay
 * calls, ledger writes and event publication; the HTTP adapter owns the
 * envelope, the status codes and the error mapping, so every method here
 * returns a business payload (or nothing for a no-content success).
 */
public interface GuildQuestOrchestrator {

    Mono<PublishQuestResponse.Data> publish(GuildPrincipal caller, PublishQuestRequest request);

    Mono<QuestsQueryResponse.Data> query(GuildPrincipal caller, QuestsQueryRequest request);

    Mono<Void> append(GuildPrincipal caller, String questId, AppendQuestRequest request);

    /** Store one round report from the receiving node; emits {@code quest.reported}. */
    Mono<Void> report(GuildPrincipal caller, String questId, ReportQuestRequest request);

    Mono<ResumeQuestResponse.Data> resume(
            GuildPrincipal caller, String questId, ResumeQuestRequest request);
}
