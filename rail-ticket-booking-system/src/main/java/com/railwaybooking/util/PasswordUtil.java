package com.railwaybooking.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * PasswordUtil - helper for secure password hashing and validation.
 *
 * Uses BCrypt with salt internally. Salt is embedded in the generated hash.
 *
 * Methods:
 *   - hashPassword(String)
 *   - verifyPassword(String plain, String hash)
 *   - isStrongPassword(String)
 *   - generateRandomPassword(int length)
 *
 * Suitable for:
 *   UserService, RegisterServlet, LoginServlet, Admin authentication
 */
public final class PasswordUtil {

    // BCrypt workload factor (higher = slower = more secure)
    private static final int WORKLOAD = 12;

    private PasswordUtil() {
        // utility class - avoid instantiation
    }

    /**
     * Hash a plain text password using BCrypt.
     *
     * @param plainPassword the raw password
     * @return hashed password (60 chars long)
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be null or empty");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORKLOAD));
    }

    /**
     * Verify a plain text password against stored BCrypt hash.
     *
     * @param plainPassword raw password entered by user
     * @param storedHash    password hash stored in DB
     * @return true if match
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }

        try {
            return BCrypt.checkpw(plainPassword, storedHash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Basic password strength check:
     *  - minimum 8 chars
     *  - must contain digit
     *  - must contain letter
     *  - must contain special character
     *
     * @param password input password
     * @return true if strong
     */
    public static boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8) return false;

        boolean digit = false;
        boolean letter = false;
        boolean special = false;

        for (char ch : password.toCharArray()) {
            if (Character.isDigit(ch)) digit = true;
            else if (Character.isLetter(ch)) letter = true;
            else special = true;
        }

        return digit && letter && special;
    }

    /**
     * Generate a random password (for forgot-password or admin user creation).
     *
     * @param length desired length (recommended >= 8)
     * @return random string
     */
    public static String generateRandomPassword(int length) {
        if (length < 4) length = 4;

        String symbols = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%&*";
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < length; i++) {
            int pos = (int) (Math.random() * symbols.length());
            sb.append(symbols.charAt(pos));
        }
        return sb.toString();
    }
}
