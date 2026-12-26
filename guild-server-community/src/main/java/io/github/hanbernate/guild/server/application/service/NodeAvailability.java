package io.github.hanbernate.guild.server.application.service;

import java.time.Instant;

/**
 * Single source for derived node status flags exposed on {@code NodeView}.
 *
 * <p>Discovery visibility is {@code enabled && worker && link_state in
 * ('UNKNOWN','ONLINE')} in the JDBC read; the shared view flags reflect the
 * registry part: {@code available = enabled && worker} and
 * {@code reported = profile_updated_at != null}.</p>
 */
public final class NodeAvailability {

    private NodeAvailability() {
    }

    public static boolean available(Boolean enabled, Boolean worker) {
        return Boolean.TRUE.equals(enabled) && Boolean.TRUE.equals(worker);
    }

    public static boolean reported(Instant profileUpdatedAt) {
        return profileUpdatedAt != null;
    }
}
