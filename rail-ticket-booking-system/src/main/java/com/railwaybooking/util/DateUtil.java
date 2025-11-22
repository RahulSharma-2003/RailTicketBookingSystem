package com.railwaybooking.util;

import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * DateUtil - helper methods for parsing, formatting and converting dates/times.
 *
 * Notes:
 *  - Default timezone for application-level formatting/parsing is DEFAULT_ZONE (Asia/Kolkata).
 *  - All formatters are thread-safe (immutable).
 *  - Provides convenience for converting to/from java.sql.Timestamp for JDBC.
 */
public final class DateUtil {

    /**
     * Default application time zone. Set to Asia/Kolkata for this project.
     * Callers may pass a different ZoneId where needed.
     */
    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Kolkata");

    // Common formatters
    public static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;                       // yyyy-MM-dd
    public static final DateTimeFormatter ISO_DATETIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;              // yyyy-MM-dd'T'HH:mm:ss
    public static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH); // 21 Nov 2025
    public static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm", Locale.ENGLISH); // 21 Nov 2025 17:35
    public static final DateTimeFormatter TIME_HM = DateTimeFormatter.ofPattern("H:mm");                      // 9:05 or 17:30
    public static final DateTimeFormatter TIME_HMS = DateTimeFormatter.ofPattern("H:mm:ss");                  // 17:30:00

    // Private - common alternate patterns we may accept when parsing
    private static final DateTimeFormatter[] FLEXIBLE_DATE_TIME_FORMATTERS = new DateTimeFormatter[] {
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,                // 2025-11-21T17:30:00
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),  // 2025-11-21 17:30:00
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),     // 2025-11-21 17:30
            DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm"),     // 21-11-2025 17:30
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"),     // 21/11/2025 17:30
            DateTimeFormatter.ISO_OFFSET_DATE_TIME               // 2025-11-21T17:30:00+05:30
    };

    private static final DateTimeFormatter[] FLEXIBLE_DATE_FORMATTERS = new DateTimeFormatter[] {
            DateTimeFormatter.ISO_LOCAL_DATE,                    // 2025-11-21
            DateTimeFormatter.ofPattern("dd-MM-uuuu"),          // 21-11-2025
            DateTimeFormatter.ofPattern("dd/MM/uuuu"),          // 21/11/2025
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH) // 21 Nov 2025
    };

    private DateUtil() { /* utility */ }

    // ------------------------
    // Parsing helpers
    // ------------------------

    /**
     * Parse an ISO date string (yyyy-MM-dd) into LocalDate.
     * Throws DateTimeParseException on invalid input.
     */
    public static LocalDate parseIsoDate(String isoDate) throws DateTimeParseException {
        Objects.requireNonNull(isoDate, "date string is null");
        return LocalDate.parse(isoDate.trim(), ISO_DATE);
    }

    /**
     * Try to parse a date string using common patterns.
     * Returns Optional.empty() if parsing failed.
     */
    public static Optional<LocalDate> tryParseDateFlexible(String dateStr) {
        if (dateStr == null) return Optional.empty();
        String s = dateStr.trim();
        if (s.isEmpty()) return Optional.empty();
        for (DateTimeFormatter f : FLEXIBLE_DATE_FORMATTERS) {
            try {
                return Optional.of(LocalDate.parse(s, f));
            } catch (DateTimeParseException ignored) { }
        }
        return Optional.empty();
    }

    /**
     * Parse a date-time string into LocalDateTime. Accepts multiple common formats.
     * Throws DateTimeParseException if none match.
     */
    public static LocalDateTime parseDateTimeFlexible(String dtStr) throws DateTimeParseException {
        Objects.requireNonNull(dtStr, "datetime string is null");
        String s = dtStr.trim();
        DateTimeParseException lastEx = null;
        for (DateTimeFormatter f : FLEXIBLE_DATE_TIME_FORMATTERS) {
            try {
                // ISO_OFFSET_DATE_TIME yields an OffsetDateTime -> convert to LocalDateTime at default zone
                if (f == DateTimeFormatter.ISO_OFFSET_DATE_TIME) {
                    OffsetDateTime odt = OffsetDateTime.parse(s, f);
                    return odt.toLocalDateTime();
                }
                return LocalDateTime.parse(s, f);
            } catch (DateTimeParseException ex) {
                lastEx = ex;
            }
        }
        throw lastEx != null ? lastEx : new DateTimeParseException("Unable to parse date-time", dtStr, 0);
    }

    // ------------------------
    // Formatting helpers
    // ------------------------

    /**
     * Format a LocalDate to ISO date string (yyyy-MM-dd).
     */
    public static String formatIsoDate(LocalDate date) {
        if (date == null) return null;
        return date.format(ISO_DATE);
    }

    /**
     * Format LocalDateTime in the application's default zone to a display-friendly string.
     * Example: "21 Nov 2025 17:35"
     */
    public static String formatForDisplay(LocalDateTime ldt) {
        if (ldt == null) return null;
        return ldt.format(DISPLAY_DATETIME);
    }

    /**
     * Format ZonedDateTime for display (uses DISPLAY_DATETIME).
     */
    public static String formatForDisplay(ZonedDateTime zdt) {
        if (zdt == null) return null;
        return zdt.withZoneSameInstant(DEFAULT_ZONE).format(DISPLAY_DATETIME);
    }

    /**
     * Format LocalDate in a friendly format: "21 Nov 2025".
     */
    public static String formatDateForDisplay(LocalDate date) {
        if (date == null) return null;
        return date.format(DISPLAY_DATE);
    }

    // ------------------------
    // Conversions to/from java.sql.Timestamp
    // ------------------------

    /**
     * Convert LocalDateTime (interpreted in given zone) to java.sql.Timestamp (UTC instant preserved).
     */
    public static Timestamp toTimestamp(LocalDateTime localDateTime, ZoneId zone) {
        if (localDateTime == null) return null;
        ZoneId zid = zone == null ? DEFAULT_ZONE : zone;
        Instant instant = localDateTime.atZone(zid).toInstant();
        return Timestamp.from(instant);
    }

    /**
     * Convert LocalDateTime using DEFAULT_ZONE to Timestamp.
     */
    public static Timestamp toTimestamp(LocalDateTime localDateTime) {
        return toTimestamp(localDateTime, DEFAULT_ZONE);
    }

    /**
     * Convert java.sql.Timestamp to LocalDateTime in given zone.
     */
    public static LocalDateTime fromTimestamp(Timestamp ts, ZoneId zone) {
        if (ts == null) return null;
        ZoneId zid = zone == null ? DEFAULT_ZONE : zone;
        return LocalDateTime.ofInstant(ts.toInstant(), zid);
    }

    /**
     * Convert java.sql.Timestamp to LocalDateTime in DEFAULT_ZONE.
     */
    public static LocalDateTime fromTimestamp(Timestamp ts) {
        return fromTimestamp(ts, DEFAULT_ZONE);
    }

    // ------------------------
    // Zoned helpers
    // ------------------------

    /**
     * Get current time as ZonedDateTime in DEFAULT_ZONE.
     */
    public static ZonedDateTime nowDefaultZone() {
        return ZonedDateTime.now(DEFAULT_ZONE);
    }

    /**
     * Convert an instant (UTC) to ZonedDateTime in the given zone.
     */
    public static ZonedDateTime toZone(Instant instant, ZoneId zone) {
        if (instant == null) return null;
        ZoneId zid = zone == null ? DEFAULT_ZONE : zone;
        return instant.atZone(zid);
    }

    /**
     * Convert a LocalDateTime from one zone to another (keeps the same instant).
     */
    public static LocalDateTime convertZone(LocalDateTime ldt, ZoneId fromZone, ZoneId toZone) {
        if (ldt == null) return null;
        ZoneId f = fromZone == null ? DEFAULT_ZONE : fromZone;
        ZoneId t = toZone == null ? DEFAULT_ZONE : toZone;
        Instant instant = ldt.atZone(f).toInstant();
        return LocalDateTime.ofInstant(instant, t);
    }

    // ------------------------
    // Day range helpers
    // ------------------------

    /**
     * Start of day (00:00:00) for a given LocalDate in the given zone, as LocalDateTime.
     */
    public static LocalDateTime startOfDay(LocalDate date, ZoneId zone) {
        if (date == null) return null;
        ZoneId zid = zone == null ? DEFAULT_ZONE : zone;
        return date.atStartOfDay(zid).toLocalDateTime();
    }

    /**
     * End of day (23:59:59.999999999) for a given LocalDate in the given zone, as LocalDateTime.
     */
    public static LocalDateTime endOfDay(LocalDate date, ZoneId zone) {
        if (date == null) return null;
        ZoneId zid = zone == null ? DEFAULT_ZONE : zone;
        ZonedDateTime zdt = date.atTime(LocalTime.MAX).atZone(zid);
        return zdt.toLocalDateTime();
    }

    // ------------------------
    // Utility convenience wrappers
    // ------------------------

    /**
     * Parse an ISO date-time string (or fall back to flexible parsing) and return a Timestamp in DEFAULT_ZONE.
     * Returns Optional.empty() when parsing fails.
     */
    public static Optional<Timestamp> tryParseToTimestamp(String dateTimeStr) {
        try {
            LocalDateTime ldt = parseDateTimeFlexible(dateTimeStr);
            return Optional.of(toTimestamp(ldt, DEFAULT_ZONE));
        } catch (DateTimeParseException | NullPointerException ex) {
            return Optional.empty();
        }
    }

    /**
     * Parse a date string flexibly into LocalDate; if parsing fails, return defaultValue.
     */
    public static LocalDate parseDateOrDefault(String dateStr, LocalDate defaultValue) {
        return tryParseDateFlexible(dateStr).orElse(defaultValue);
    }

    /**
     * Safe parse of ISO date; returns Optional.empty() on null/invalid.
     */
    public static Optional<LocalDate> tryParseIsoDate(String dateStr) {
        if (dateStr == null) return Optional.empty();
        try {
            return Optional.of(parseIsoDate(dateStr));
        } catch (DateTimeParseException ex) {
            return Optional.empty();
        }
    }
}
