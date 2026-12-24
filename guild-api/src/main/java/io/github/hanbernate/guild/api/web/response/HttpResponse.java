package io.github.hanbernate.guild.api.web.response;

import io.github.hanbernate.guild.api.GuildIds;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Unified HTTP envelope for every control-route response.
 *
 * <p>Business payload lives in {@code data} (an object or an array); the system
 * layer — status code, model-facing explanation and trace id — lives outside it.
 * Endpoint responses extend this type with their own {@code Data} class, so a
 * caller always reads {@code {code, error, traceId, data}}.</p>
 *
 * <p>{@code code} is the empty string on success and a stable wire code such as
 * {@code conflict} on failure. The status and error codes follow
 * {@code GuildErrorCode}.</p>
 *
 * @param <T> business payload type, either an object or a list
 */
@Schema(description = "Unified response envelope: business data in `data`, system status outside it")
public class HttpResponse<T> {

    /** Success code: the empty string. */
    public static final String CODE_OK = "";

    @Schema(description = "Empty on success; stable error code otherwise", example = "conflict")
    private String code = CODE_OK;

    @Schema(description = "Model-facing explanation; only set on failure")
    private String error;

    @Schema(description = "Correlation id, also written to the request log",
            example = "8c3ab67550ba44d6bacf43b22656bf93")
    private String traceId;

    @Schema(description = "Business payload: an object or an array, per endpoint")
    private T data;

    public HttpResponse() {
    }

    public HttpResponse(T data) {
        this.data = data;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = GuildIds.blankToNull(code) == null ? CODE_OK : code;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = GuildIds.blankToNull(error);
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = GuildIds.blankToNull(traceId);
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    /** True when this envelope carries no error code. Not a bean getter, so it is not serialized. */
    public boolean ok() {
        return code.isEmpty();
    }

    /** Success envelope around a payload. */
    public static <T> HttpResponse<T> of(T data) {
        return new HttpResponse<>(data);
    }

    /** Failure envelope: {@code data} stays empty. */
    public static <T> HttpResponse<T> failure(String code, String error, String traceId) {
        HttpResponse<T> response = new HttpResponse<>();
        response.setCode(code);
        response.setError(error);
        response.setTraceId(traceId);
        return response;
    }
}
