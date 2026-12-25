package io.github.hanbernate.guild.api.jsonbom;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import io.github.hanbernate.jsonbom.api.ValueHandler;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Locale;

/**
 * jsonbom value handler for date/time fields.
 *
 * <p>Formatting contract:</p>
 * <ul>
 *   <li>The BOM leaf value is a Java {@link DateTimeFormatter} pattern, for
 *   example {@code yyyy-MM-dd'T'HH:mm:ss.SSSXXX}. Patterns are interpreted
 *   with {@link Locale#ROOT} and {@code UTC}.</li>
 *   <li>A blank leaf falls back to {@link DateTimeFormatter#ISO_INSTANT}.</li>
 *   <li>{@code epochMillis} and {@code epochSeconds} are accepted as
 *   case-sensitive convenience tokens and return decimal strings.</li>
 *   <li>The source model value may be an {@link Instant},
 *   {@link OffsetDateTime}, {@link ZonedDateTime}, {@link LocalDateTime}
 *   (interpreted as UTC), {@link Date}, epoch-millis number, or an ISO string.
 *   Strings are parsed as instant, offset date-time, local date-time (UTC), then
 *   epoch millis.</li>
 *   <li>An invalid pattern raises {@code GuildException(REQUEST)}; an
 *   unsupported or unparseable source raises {@code GuildException(SERVER)}.
 *   Both preserve the underlying exception as the cause.</li>
 * </ul>
 */
public final class DateTimeValueHandler implements ValueHandler<String> {

    private static final String EPOCH_MILLIS = "epochMillis";
    private static final String EPOCH_SECONDS = "epochSeconds";

    @Override
    public String apply(Object model, String bomValue) {
        if (model == null) {
            return null;
        }
        Instant instant = toInstant(model);
        if (instant == null) {
            return null;
        }
        String pattern = bomValue == null || bomValue.isBlank() ? null : bomValue;
        if (pattern == null) {
            return DateTimeFormatter.ISO_INSTANT.format(instant);
        }
        if (EPOCH_MILLIS.equals(pattern)) {
            return Long.toString(instant.toEpochMilli());
        }
        if (EPOCH_SECONDS.equals(pattern)) {
            return Long.toString(instant.getEpochSecond());
        }
        try {
            return DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
                    .withZone(ZoneOffset.UTC)
                    .format(instant);
        } catch (IllegalArgumentException failure) {
            throw new GuildException(GuildErrorCode.REQUEST,
                    "invalid date pattern: " + pattern, failure);
        }
    }

    private static Instant toInstant(Object model) {
        if (model instanceof Instant instant) {
            return instant;
        }
        if (model instanceof OffsetDateTime value) {
            return value.toInstant();
        }
        if (model instanceof ZonedDateTime value) {
            return value.toInstant();
        }
        if (model instanceof LocalDateTime value) {
            return value.toInstant(ZoneOffset.UTC);
        }
        if (model instanceof Date value) {
            return value.toInstant();
        }
        if (model instanceof Number value) {
            return Instant.ofEpochMilli(value.longValue());
        }
        if (model instanceof String value) {
            if (value.isBlank()) {
                return null;
            }
            RuntimeException lastFailure = null;
            try {
                return Instant.parse(value);
            } catch (DateTimeParseException failure) {
                lastFailure = failure;
            }
            try {
                return OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException failure) {
                lastFailure = failure;
            }
            try {
                return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
            } catch (DateTimeParseException failure) {
                lastFailure = failure;
            }
            try {
                return Instant.ofEpochMilli(Long.parseLong(value));
            } catch (NumberFormatException failure) {
                lastFailure = failure;
                throw new GuildException(GuildErrorCode.SERVER,
                        "unsupported date value: " + value, lastFailure);
            }
        }
        throw new GuildException(GuildErrorCode.SERVER,
                "unsupported date value type: " + model.getClass().getName());
    }
}
