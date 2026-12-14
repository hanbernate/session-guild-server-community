package io.github.hanbernate.guild.server.application.api;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.AppendQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildQuestCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeQuestResult;
import io.github.hanbernate.guild.server.application.orchestrator.WorkspaceRegistrationResult;
import io.github.hanbernate.guild.server.application.orchestrator.event.GuildStreamEvent;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Query-slice facade: only the read side is implemented.
 *
 * <p>Everything else fails explicitly with {@code server} so the shared HTTP
 * interface still has every endpoint but nobody mistakes a placeholder for
 * working behavior. Command handling arrives in the next slice.</p>
 */
@Component
public class CommunityGuildOrchestrator implements
        GuildNodeOrchestrator,
        GuildQuestCommandOrchestrator,
        GuildWorkspaceOrchestrator,
        GuildBlobOrchestrator,
        GuildEventOrchestrator {

    public CommunityGuildOrchestrator() {
    }

    @Override
    public Mono<AvailableNodesResult> availableNodes(
            Mono<AvailableNodesQuery> query, Mono<GuildPrincipal> caller) {
        return notImplemented("availableNodes");
    }

    @Override
    public Mono<WorkspaceRegistrationResult> register(
            Mono<RegisterWorkspacesCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("registerWorkspaces");
    }

    @Override
    public Mono<PublishQuestResult> publish(
            Mono<PublishQuestCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("publishQuest");
    }

    @Override
    public Mono<Void> append(
            Mono<AppendQuestCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("appendQuest");
    }

    @Override
    public Mono<Void> report(
            Mono<ReportQuestCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("reportQuest");
    }

    @Override
    public Mono<ResumeQuestResult> resume(
            Mono<ResumeQuestCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("resumeQuest");
    }

    @Override
    public Mono<BlobRef> upload(
            Mono<BlobUploadCommand> command,
            Flux<DataBuffer> body,
            Mono<GuildPrincipal> caller) {
        return body.then(notImplemented("uploadBlob"));
    }

    @Override
    public Mono<BlobDownload> download(
            Mono<BlobDownloadQuery> query, Mono<GuildPrincipal> caller) {
        return notImplemented("downloadBlob");
    }

    @Override
    public Flux<GuildStreamEvent> events(
            Mono<EventStreamQuery> query, Mono<GuildPrincipal> caller) {
        return Flux.error(notImplementedError("subscribeEvents"));
    }

    private static <T> Mono<T> notImplemented(String operation) {
        return Mono.error(notImplementedError(operation));
    }

    private static GuildException notImplementedError(String operation) {
        return new GuildException(GuildErrorCode.SERVER,
                operation + " is not implemented in the query slice");
    }
}
