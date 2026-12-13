package io.github.hanbernate.guild.api.control.v1;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Plugin-compatible error body.
 */
@Schema(description = "Protocol error")
public record ErrorResponse(
        @Schema(description = "Always false") boolean ok,
        @Schema(description = "Protocol version", example = "1") int protocol,
        @Schema(description = "Stable machine-readable code", example = "conflict") String code,
        @Schema(description = "Human-readable explanation") String error,
        @Schema(description = "Correlation id for logs") String traceId
) {

    public ErrorResponse {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        code = GuildIds.requireNonBlank(code, "code");
        error = GuildIds.requireNonBlank(error, "error");
        traceId = GuildIds.blankToNull(traceId);
    }

    public static ErrorResponse of(GuildErrorCode code, String message, String traceId) {
        return new ErrorResponse(false, GuildProtocol.VERSION, code.wireCode(), message, traceId);
    }
}
