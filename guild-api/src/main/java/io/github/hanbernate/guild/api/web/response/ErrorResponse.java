package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.github.hanbernate.guild.api.GuildProtocol;
import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Plugin-compatible error body.
 */
@Schema(description = "Protocol error")
public class ErrorResponse {

    @Schema(description = "Always false")
    private boolean ok;

    @Schema(description = "Protocol version", example = "1")
    private int protocol = GuildProtocol.VERSION;

    @Schema(description = "Stable machine-readable code", example = "conflict")
    private String code;

    @Schema(description = "Human-readable explanation")
    private String error;

    @Schema(description = "Correlation id for logs")
    private String traceId;

    public ErrorResponse() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public int getProtocol() {
        return protocol;
    }

    public void setProtocol(int protocol) {
        if (protocol != GuildProtocol.VERSION) {
            throw new IllegalArgumentException("unsupported protocol: " + protocol);
        }
        this.protocol = protocol;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = GuildIds.requireNonBlank(code, "code");
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = GuildIds.requireNonBlank(error, "error");
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = GuildIds.blankToNull(traceId);
    }

    public static ErrorResponse of(GuildErrorCode code, String message, String traceId) {
        ErrorResponse response = new ErrorResponse();
        response.setCode(code.wireCode());
        response.setError(message);
        response.setTraceId(traceId);
        return response;
    }
}
