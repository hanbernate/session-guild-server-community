package io.github.hanbernate.guild.api.orchestrator;

/**
 * Aggregate contract implemented by one edition-specific component.
 *
 * <p>Editions may implement the four interfaces in one class or split them;
 * the HTTP adapter depends on the narrow interfaces it needs. This aggregate
 * exists so a server can expose a single bean for wiring and tests.</p>
 */
public interface GuildOrchestrator extends
        GuildNodeOrchestrator,
        GuildQuestOrchestrator,
        GuildBlobOrchestrator,
        GuildEventOrchestrator {
}
