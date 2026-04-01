package com.thirdeye.crypto;

import java.security.SecureRandom;
import java.util.List;

public class PasswordGenerator {
    public static final String UPPER       = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static final String LOWER       = "abcdefghijklmnopqrstuvwxyz";
    public static final String DIGITS      = "0123456789";
    public static final String PUNCTUATION = "!@#$%^&*()-_=+[]{}|;:,.<>?";
    private static final SecureRandom random = new SecureRandom();

    /** Quick strong password using all character classes. */
    public static String generateStrongPassword(int length) {
        return generate(length, true, true, true, true);
    }

    /**
     * Configurable generator — uses only the selected character classes.
     * Falls back to lowercase if all classes are disabled.
     */
    public static String generate(int length, boolean useUpper, boolean useLower,
                                  boolean useDigits, boolean useSymbols) {
        if (length < 4) length = 4;

        StringBuilder pool = new StringBuilder();
        List<Character> guaranteed = new java.util.ArrayList<>();

        if (useUpper)   { pool.append(UPPER);       guaranteed.add(UPPER.charAt(random.nextInt(UPPER.length()))); }
        if (useLower)   { pool.append(LOWER);       guaranteed.add(LOWER.charAt(random.nextInt(LOWER.length()))); }
        if (useDigits)  { pool.append(DIGITS);      guaranteed.add(DIGITS.charAt(random.nextInt(DIGITS.length()))); }
        if (useSymbols) { pool.append(PUNCTUATION); guaranteed.add(PUNCTUATION.charAt(random.nextInt(PUNCTUATION.length()))); }

        // Fallback
        if (pool.length() == 0) { pool.append(LOWER); guaranteed.add(LOWER.charAt(random.nextInt(LOWER.length()))); }

        String poolStr = pool.toString();
        StringBuilder sb = new StringBuilder();
        for (Character c : guaranteed) sb.append(c);
        while (sb.length() < length) sb.append(poolStr.charAt(random.nextInt(poolStr.length())));

        // Fisher-Yates shuffle
        char[] arr = sb.toString().toCharArray();
        for (int i = arr.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char tmp = arr[i]; arr[i] = arr[j]; arr[j] = tmp;
        }
        return new String(arr);
    }
}
