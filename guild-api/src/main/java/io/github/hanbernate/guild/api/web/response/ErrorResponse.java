package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Failure envelope: same shape as every other response, with {@code code} set
 * and {@code data} empty.
 */
@Schema(description = "Failure envelope: code and explanation outside, no data")
public class ErrorResponse extends HttpResponse<Void> {

    public ErrorResponse() {
    }

    public static ErrorResponse of(GuildErrorCode code, String message, String traceId) {
        ErrorResponse response = new ErrorResponse();
        response.setCode(code.wireCode());
        response.setError(message);
        response.setTraceId(traceId);
        return response;
    }
}
