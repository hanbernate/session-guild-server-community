package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.web.request.AppendQuestRequest;
import io.github.hanbernate.guild.api.web.response.AppendQuestResponse;
import io.github.hanbernate.guild.api.web.request.BatchStatusRequest;
import io.github.hanbernate.guild.api.web.response.BatchStatusResponse;
import io.github.hanbernate.guild.api.web.request.CancelQuestRequest;
import io.github.hanbernate.guild.api.web.response.CancelQuestResponse;
import io.github.hanbernate.guild.api.web.request.PublishQuestRequest;
import io.github.hanbernate.guild.api.web.response.PublishQuestResponse;
import io.github.hanbernate.guild.api.web.response.QuestStatusResponse;
import io.github.hanbernate.guild.api.web.request.ResumeQuestRequest;
import io.github.hanbernate.guild.api.web.response.ResumeQuestResponse;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Quest lifecycle orchestration: idempotent publish, status, append, resume
 * and cancel. The implementation owns relay calls, ledger writes and event
 * publication; the HTTP layer owns only wire mapping.
 */
public interface GuildQuestOrchestrator {

    Mono<PublishQuestResponse> publish(GuildPrincipal caller, PublishQuestRequest request);

    Mono<QuestStatusResponse> status(GuildPrincipal caller, String questId, String sessionId);

    Mono<BatchStatusResponse> batchStatus(GuildPrincipal caller, BatchStatusRequest request);

    Mono<AppendQuestResponse> append(GuildPrincipal caller, String questId, AppendQuestRequest request);

    Mono<ResumeQuestResponse> resume(GuildPrincipal caller, String questId, ResumeQuestRequest request);

    Mono<CancelQuestResponse> cancel(GuildPrincipal caller, String questId, CancelQuestRequest request);
}
