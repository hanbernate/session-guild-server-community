package io.github.hanbernate.guild.api.jsonbom;

import io.github.hanbernate.guild.api.error.GuildErrorCode;
import io.github.hanbernate.guild.api.error.GuildException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Date/time BOM leaves: Java {@code DateTimeFormatter} patterns in UTC with
 * {@link Locale#ROOT}, {@code ISO_INSTANT} for a blank leaf, and the
 * {@code epochMillis}/{@code epochSeconds} convenience tokens.
 */
class DateTimeValueHandlerTest {

    private static final Instant MOMENT = Instant.parse("2026-12-20T00:00:00Z");
    private final DateTimeValueHandler handler = new DateTimeValueHandler();

    @Test
    void blankLeafFallsBackToIsoInstant() {
        assertEquals("2026-12-20T00:00:00Z", handler.apply(MOMENT, null));
        assertEquals("2026-12-20T00:00:00Z", handler.apply(MOMENT, ""));
        assertEquals("2026-12-20T00:00:00Z", handler.apply(MOMENT, "   "));
    }

    @Test
    void patternIsFormattedInUtc() {
        assertEquals("2026-12-20T00:00:00.000Z",
                handler.apply(MOMENT, "yyyy-MM-dd'T'HH:mm:ss.SSSXXX"));
        assertEquals("2026-12-20", handler.apply(MOMENT, "yyyy-MM-dd"));
        // Formatting is pinned to UTC regardless of the caller's zone.
        assertEquals("00:00", handler.apply(MOMENT, "HH:mm"));
        assertEquals("00:00", handler.apply(
                OffsetDateTime.ofInstant(MOMENT, ZoneOffset.ofHours(8)), "HH:mm"));
    }

    @Test
    void patternUsesLocaleRootEvenWhenTheDefaultLocaleIsNotEnglish() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("Dec", handler.apply(MOMENT, "MMM"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void epochTokensReturnDecimalStrings() {
        assertEquals(Long.toString(MOMENT.toEpochMilli()), handler.apply(MOMENT, "epochMillis"));
        assertEquals(Long.toString(MOMENT.getEpochSecond()), handler.apply(MOMENT, "epochSeconds"));
    }

    @Test
    void nullModelOrUnparseableBlankSourceIsEmpty() {
        assertNull(handler.apply(null, "yyyy-MM-dd"));
        assertNull(handler.apply("", "yyyy-MM-dd"));
        assertNull(handler.apply(null, null));
    }

    @Test
    void sourceModelAcceptsInstantDateAndEpochNumbers() {
        assertEquals("2026-12-20T00:00:00Z", handler.apply(Date.from(MOMENT), null));
        assertEquals(Long.toString(MOMENT.toEpochMilli()), handler.apply(MOMENT.toEpochMilli(), "epochMillis"));
        assertEquals("2026-12-20T00:00:00Z",
                handler.apply(OffsetDateTime.ofInstant(MOMENT, ZoneOffset.UTC), null));
        assertEquals("2026-12-20T00:00:00Z",
                handler.apply(LocalDateTime.ofInstant(MOMENT, ZoneOffset.UTC), null));
    }

    @Test
    void sourceStringsParseAsInstantOffsetLocalThenEpochMillis() {
        assertEquals("2026-12-20T00:00:00Z", handler.apply("2026-12-20T00:00:00Z", null));
        assertEquals("2026-12-20T00:00:00Z",
                handler.apply("2026-12-20T08:00:00+08:00", null));
        assertEquals("2026-12-20T00:00:00Z",
                handler.apply("2026-12-20T00:00:00", null));
        assertEquals(Long.toString(MOMENT.toEpochMilli()),
                handler.apply(Long.toString(MOMENT.toEpochMilli()), "epochMillis"));
    }

    @Test
    void invalidPatternIsARequestFailureWithTheCause() {
        GuildException failure = assertThrows(GuildException.class,
                () -> handler.apply(MOMENT, "yyyy-MM-dd'unclosed"));

        assertEquals(GuildErrorCode.REQUEST, failure.code());
        assertTrue(failure.getMessage().contains("invalid date pattern"));
        assertTrue(failure.getCause() instanceof IllegalArgumentException);
    }

    @Test
    void unsupportedSourceIsAServerFailure() {
        GuildException failure = assertThrows(GuildException.class,
                () -> handler.apply(Boolean.TRUE, null));

        assertEquals(GuildErrorCode.SERVER, failure.code());
        assertTrue(failure.getMessage().contains("unsupported date value type"));
    }

    @Test
    void unparseableSourceStringIsAServerFailureWithTheCause() {
        GuildException failure = assertThrows(GuildException.class,
                () -> handler.apply("not-a-date", null));

        assertEquals(GuildErrorCode.SERVER, failure.code());
        assertTrue(failure.getCause() != null);
    }
}
