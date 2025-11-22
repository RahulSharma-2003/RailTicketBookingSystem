package com.railwaybooking.util;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PNRGenerator - thread-safe generator for booking PNRs.
 *
 * Strategy:
 *  - Use current epoch millis encoded in base36 (compact timestamp)
 *  - Add a small atomic counter to avoid collisions within same millisecond
 *  - Append cryptographically-random characters for unpredictability
 *  - Remove visually ambiguous characters from alphabet to improve readability
 *
 * Result example: "K9Z7P-3G5" or "K9Z7P3G5T" depending on configured format.
 *
 * Notes:
 *  - This generator does not check the database for uniqueness. For absolute guarantee,
 *    persist with a UNIQUE constraint on the pnr column and retry generation on duplicate-key error.
 *  - Default length is ~10 characters (timestamp part + seq + random suffix) — adjustable via constructors.
 */
public final class PNRGenerator {

    // Alphabet excludes ambiguous characters: 0,O,1,I,l
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private static final SecureRandom RANDOM = new SecureRandom();

    // Small rolling counter to further reduce chance of collision within same millisecond
    private final AtomicInteger seq = new AtomicInteger(0);

    // How many random characters to append (tunable)
    private final int randomChars;

    // Whether to include a dash separator for readability
    private final boolean useSeparator;

    // Singleton default instance for convenience
    private static final PNRGenerator DEFAULT = new PNRGenerator(4, true);

    /**
     * Create a PNRGenerator.
     *
     * @param randomChars   number of random characters to append (>=1 suggested)
     * @param useSeparator  true to place a separator between timestamp+seq and random part
     */
    public PNRGenerator(int randomChars, boolean useSeparator) {
        if (randomChars < 1) throw new IllegalArgumentException("randomChars must be >= 1");
        this.randomChars = randomChars;
        this.useSeparator = useSeparator;
    }

    /**
     * Convenience: get default generator (4 random chars, separator used).
     */
    public static PNRGenerator getDefault() {
        return DEFAULT;
    }

    /**
     * Generate a new PNR string.
     *
     * Example output: "K9Z7P-3G5T"
     *
     * @return uppercase alphanumeric PNR (no whitespace)
     */
    public String generate() {
        // 1) timestamp part: base36 of epoch millis (compact)
        long now = Instant.now().toEpochMilli();
        String tsPart = Long.toString(now, 36).toUpperCase(Locale.ROOT);

        // 2) small seq (mod 1000) to avoid collisions if multiple threads in same ms
        int s = seq.getAndIncrement() & 0x7FFFFFFF;
        // keep seq small and readable: take lower 3 digits in base36
        String seqPart = Integer.toString(s % 46656, 36).toUpperCase(Locale.ROOT); // 46656=36^3

        // pad seqPart to fixed width (3 chars) for stable length
        seqPart = padLeft(seqPart, 3, '0');

        // 3) random suffix
        String randomPart = randomString(randomChars);

        // Combine
        String combined = tsPart + seqPart + (useSeparator ? "-" : "") + randomPart;
        // For safety, uppercase and remove any unexpected chars (shouldn't be needed)
        return combined.toUpperCase(Locale.ROOT);
    }

    /**
     * Generate a PNR with a custom prefix (e.g., "USR", "AGT") for easier grouping.
     * Prefix will be sanitized (uppercase, non-alphanum removed) and followed by a dash.
     *
     * @param prefix custom prefix (nullable)
     * @return generated PNR with prefix, e.g. "USR-K9Z7P-3G5T"
     */
    public String generateWithPrefix(String prefix) {
        String p = (prefix == null) ? "" : prefix.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (p.isEmpty()) return generate();
        return p + "-" + generate();
    }

    // ----------------------
    // Internal helpers
    // ----------------------

    private String randomString(int length) {
        char[] buf = new char[length];
        for (int i = 0; i < length; i++) {
            buf[i] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
        }
        return new String(buf);
    }

    private static String padLeft(String s, int width, char ch) {
        if (s == null) s = "";
        if (s.length() >= width) return s;
        StringBuilder sb = new StringBuilder(width);
        for (int i = s.length(); i < width; i++) sb.append(ch);
        sb.append(s);
        return sb.toString();
    }

    // Utility static methods for callers who don't want to instantiate generator

    /**
     * Convenience static method to generate using default generator.
     */
    public static String generatePNR() {
        return getDefault().generate();
    }

    /**
     * Convenience static method to generate with prefix using default generator.
     */
    public static String generatePNRWithPrefix(String prefix) {
        return getDefault().generateWithPrefix(prefix);
    }
}
