package io.github.hanbernate.guild.server.application.orchestrator;

import io.github.hanbernate.guild.api.model.GuildPrincipal;
import reactor.core.publisher.Mono;

/**
 * Plugin-facing node profile reporting.
 *
 * <p>The orchestrator implementation is the transaction and IO boundary: it
 * calls the pure {@code NodeReportService}, invokes the table-scoped IO ports,
 * and reloads the auth registry after a successful write. Admin registry
 * operations live in the community-only {@code server.admin} module and are
 * not implemented by this plugin-facing interface.</p>
 */
public interface GuildNodeRegistryOrchestrator {

    Mono<NodeReportResult> reportNode(
            Mono<ReportNodeCommand> command,
            Mono<GuildPrincipal> caller
    );
}
