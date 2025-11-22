package com.railwaybooking.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ValidationUtil - small collection of reusable input validation helpers
 * for the Rail Ticket Booking System.
 *
 * Keep validation logic simple and deterministic (no side effects).
 *
 * Usage examples:
 *   ValidationUtil.isValidEmail("a@b.com");
 *   ValidationUtil.isValidPhone("+919812345678");
 *   ValidationUtil.normalizeEmail(" USER@Example.COM ");
 */
public final class ValidationUtil {

    private ValidationUtil() {
        // utility
    }

    // Basic email pattern (RFC5322 full is huge; this one is pragmatic)
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE);

    // Indian-style phone (allow +country and digits), generic international-ish
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^(?:\\+?\\d{1,3})?[ -]?(?:\\d{6,14})$");

    // Name: letters, spaces, dots, hyphens and apostrophes. Min 1, max 100
    private static final Pattern NAME_PATTERN = Pattern.compile(
            "^[\\p{L} .'-]{1,100}$");

    // Station code: 2-6 uppercase alphanumeric (e.g. NDLS, CSMT)
    private static final Pattern STATION_CODE_PATTERN = Pattern.compile(
            "^[A-Z0-9]{2,6}$");

    // Train number: usually numeric, allow 2-6 digits or alnum; enforce non-empty
    private static final Pattern TRAIN_NUMBER_PATTERN = Pattern.compile(
            "^[A-Z0-9-]{1,8}$", Pattern.CASE_INSENSITIVE);

    // Date formatter used in admin forms and APIs: yyyy-MM-dd
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    /**
     * Returns true if the provided email looks valid.
     *
     * This method is intentionally pragmatic — it prevents obviously invalid emails
     * but does not guarantee the address exists.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) return false;
        String e = email.trim();
        if (e.length() < 3 || e.length() > 254) return false;
        return EMAIL_PATTERN.matcher(e).matches();
    }

    /**
     * Normalizes an email for storage/lookup: trims and lowercases.
     * Returns null when input is null or empty after trimming.
     */
    public static String normalizeEmail(String email) {
        if (email == null) return null;
        String e = email.trim().toLowerCase(Locale.ROOT);
        return e.isEmpty() ? null : e;
    }

    /**
     * Validates a phone number.
     *
     * Accepts:
     *  - digits with optional leading +country
     *  - spaces or single hyphen separators
     *
     * This is deliberately permissive; use a stricter regex for region-specific rules.
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null) return false;
        String p = phone.trim();
        if (p.length() < 6 || p.length() > 20) return false;
        return PHONE_PATTERN.matcher(p).matches();
    }

    /**
     * Validates a person's name.
     */
    public static boolean isValidName(String name) {
        if (name == null) return false;
        String n = name.trim();
        if (n.length() < 1 || n.length() > 100) return false;
        return NAME_PATTERN.matcher(n).matches();
    }

    /**
     * Validates station code (expected uppercase alphanumeric short code).
     * Call normalizeStationCode(...) before checking where appropriate.
     */
    public static boolean isValidStationCode(String code) {
        if (code == null) return false;
        String c = code.trim().toUpperCase(Locale.ROOT);
        if (c.length() < 2 || c.length() > 6) return false;
        return STATION_CODE_PATTERN.matcher(c).matches();
    }

    /**
     * Normalize station code (trim + uppercase). Returns null for null/empty input.
     */
    public static String normalizeStationCode(String code) {
        if (code == null) return null;
        String c = code.trim().toUpperCase(Locale.ROOT);
        return c.isEmpty() ? null : c;
    }

    /**
     * Validates train number (pragmatic).
     */
    public static boolean isValidTrainNumber(String trainNumber) {
        if (trainNumber == null) return false;
        String t = trainNumber.trim();
        if (t.length() < 1 || t.length() > 8) return false;
        return TRAIN_NUMBER_PATTERN.matcher(t).matches();
    }

    /**
     * Parse ISO date (yyyy-MM-dd). Returns null if input is null/empty.
     * Throws DateTimeParseException for invalid formats.
     */
    public static LocalDate parseIsoDate(String date) throws DateTimeParseException {
        if (date == null) return null;
        String d = date.trim();
        if (d.isEmpty()) return null;
        return LocalDate.parse(d, DATE_FORMATTER);
    }

    /**
     * Validate that the provided date string is a valid ISO date and optionally
     * that it is not in the past.
     *
     * @param dateStr ISO date (yyyy-MM-dd)
     * @param disallowPast if true, returns false when the date is before today
     */
    public static boolean isValidIsoDate(String dateStr, boolean disallowPast) {
        try {
            LocalDate dt = parseIsoDate(dateStr);
            if (dt == null) return false;
            if (disallowPast && dt.isBefore(LocalDate.now())) return false;
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    /**
     * Basic check for positive integer inputs (numeric string).
     */
    public static boolean isPositiveInteger(String s) {
        if (s == null) return false;
        try {
            int v = Integer.parseInt(s.trim());
            return v > 0;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    /**
     * Safe parse int with default value on failure.
     */
    public static int parseIntOr(String s, int defaultValue) {
        if (s == null) return defaultValue;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    /**
     * Check if a seat count is sane (positive and not excessive).
     * Uses a sane upper bound to avoid abuse (default 100).
     */
    public static boolean isValidSeatCount(int seats) {
        return seats > 0 && seats <= 100;
    }

    /**
     * Simple HTML-escape replacement for a few chars to avoid XSS when printing user input
     * into JSPs when you don't use JSTL <c:out> or proper templating.
     *
     * Note: prefer using JSP/JSTL expression escaping or a templating library. This helper is small.
     */
    public static String escapeHtml(String s) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '&': sb.append("&amp;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#x27;"); break;
                case '/': sb.append("&#x2F;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
}
