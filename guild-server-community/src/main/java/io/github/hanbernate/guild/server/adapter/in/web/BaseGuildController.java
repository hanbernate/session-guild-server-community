package io.github.hanbernate.guild.server.adapter.in.web;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.guild.api.web.response.ErrorResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.stream.Collectors;

/**
 * Shared HTTP error mapping for every community controller.
 *
 * <p>Subclasses inherit the {@code @ExceptionHandler} methods, so plugin and
 * admin controllers do not duplicate the {@code ErrorResponse} mapping.</p>
 */
public abstract class BaseGuildController {

    @ExceptionHandler(GuildException.class)
    public ResponseEntity<ErrorResponse> handleGuildException(GuildException failure) {
        GuildErrorCode code = failure.code();
        return ResponseEntity.status(code.httpStatus())
                .body(ErrorResponse.of(code, failure.getMessage(), null));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException failure) {
        return ResponseEntity.status(GuildErrorCode.REQUEST.httpStatus())
                .body(ErrorResponse.of(GuildErrorCode.REQUEST, failure.getMessage(), null));
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ErrorResponse> handleValidation(WebExchangeBindException failure) {
        String message = failure.getAllErrors().stream()
                .map(this::validationMessage)
                .distinct()
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "request validation failed";
        }
        return ResponseEntity.status(GuildErrorCode.REQUEST.httpStatus())
                .body(ErrorResponse.of(GuildErrorCode.REQUEST, message, null));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(
            HandlerMethodValidationException failure) {
        String message = failure.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> {
                            String name = result.getMethodParameter().getParameterName();
                            return (name == null ? "parameter" : name)
                                    + ": " + error.getDefaultMessage();
                        }))
                .distinct()
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "request validation failed";
        }
        return ResponseEntity.status(GuildErrorCode.REQUEST.httpStatus())
                .body(ErrorResponse.of(GuildErrorCode.REQUEST, message, null));
    }

    private String validationMessage(ObjectError error) {
        String target = error instanceof FieldError field
                ? field.getField()
                : error.getObjectName();
        return target + ": " + error.getDefaultMessage();
    }
}
