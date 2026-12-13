package io.github.hanbernate.guild.api.error;

/**
 * Transport-neutral failure raised by an orchestrator.
 *
 * <p>The HTTP adapter maps {@link #code()} to the status in
 * {@link GuildErrorCode#httpStatus()} and writes the plugin-compatible
 * {@code {ok, code, error, protocol}} body. Throwing a specific exception keeps
 * domain code free of HTTP types.</p>
 */
public class GuildException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final GuildErrorCode code;

    public GuildException(GuildErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public GuildException(GuildErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public GuildErrorCode code() {
        return code;
    }
}
