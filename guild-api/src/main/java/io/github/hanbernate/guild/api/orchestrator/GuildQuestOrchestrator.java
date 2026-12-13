package io.github.hanbernate.guild.api.orchestrator;

import io.github.hanbernate.guild.api.control.v1.AppendQuestRequest;
import io.github.hanbernate.guild.api.control.v1.AppendQuestResponse;
import io.github.hanbernate.guild.api.control.v1.BatchStatusRequest;
import io.github.hanbernate.guild.api.control.v1.BatchStatusResponse;
import io.github.hanbernate.guild.api.control.v1.CancelQuestRequest;
import io.github.hanbernate.guild.api.control.v1.CancelQuestResponse;
import io.github.hanbernate.guild.api.control.v1.PublishQuestRequest;
import io.github.hanbernate.guild.api.control.v1.PublishQuestResponse;
import io.github.hanbernate.guild.api.control.v1.QuestStatusResponse;
import io.github.hanbernate.guild.api.control.v1.ResumeQuestRequest;
import io.github.hanbernate.guild.api.control.v1.ResumeQuestResponse;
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
