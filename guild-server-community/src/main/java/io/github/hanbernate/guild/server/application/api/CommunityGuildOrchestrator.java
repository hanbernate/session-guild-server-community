package io.github.hanbernate.guild.server.application.api;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.server.domain.model.BlobDownload;
import io.github.hanbernate.guild.server.domain.model.BlobRef;
import io.github.hanbernate.guild.api.model.GuildPrincipal;
import io.github.hanbernate.guild.server.application.orchestrator.AppendCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesQuery;
import io.github.hanbernate.guild.server.application.orchestrator.AvailableNodesResult;
import io.github.hanbernate.guild.server.application.orchestrator.BlobDownloadQuery;
import io.github.hanbernate.guild.server.application.orchestrator.BlobUploadCommand;
import io.github.hanbernate.guild.server.application.orchestrator.EventStreamQuery;
import io.github.hanbernate.guild.server.application.orchestrator.GuildBlobOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildEventOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildNodeOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildCommissionCommandOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.GuildWorkspaceOrchestrator;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.PublishCommissionResult;
import io.github.hanbernate.guild.server.application.orchestrator.RegisterWorkspacesCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ReportCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionCommand;
import io.github.hanbernate.guild.server.application.orchestrator.ResumeCommissionResult;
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
        GuildCommissionCommandOrchestrator,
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
    public Mono<PublishCommissionResult> publish(
            Mono<PublishCommissionCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("publishCommission");
    }

    @Override
    public Mono<Void> append(
            Mono<AppendCommissionCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("appendCommission");
    }

    @Override
    public Mono<Void> report(
            Mono<ReportCommissionCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("reportCommission");
    }

    @Override
    public Mono<ResumeCommissionResult> resume(
            Mono<ResumeCommissionCommand> command, Mono<GuildPrincipal> caller) {
        return notImplemented("resumeCommission");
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
