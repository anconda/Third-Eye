package com.thirdeye.crypto;

/**
 * Analyzes password strength and returns a score from 0 (very weak) to 4 (very strong).
 * Uses a combination of length checks, character-class diversity, and pattern penalties.
 */
public class PasswordStrengthAnalyzer {

    public enum Strength {
        VERY_WEAK(0, "Very Weak",  "#ff3b3b"),
        WEAK     (1, "Weak",       "#ff7a00"),
        FAIR     (2, "Fair",       "#f0c400"),
        STRONG   (3, "Strong",     "#4caf50"),
        VERY_STRONG(4, "Very Strong", "#00e5a0");

        public final int level;
        public final String label;
        public final String color;

        Strength(int level, String label, String color) {
            this.level = level;
            this.label = label;
            this.color = color;
        }
    }

    /**
     * Evaluates the password and returns a {@link Strength} rating.
     */
    public static Strength evaluate(String password) {
        if (password == null || password.isEmpty()) return Strength.VERY_WEAK;

        int score = 0;

        // --- Length scoring ---
        int len = password.length();
        if (len >= 8)  score++;
        if (len >= 12) score++;
        if (len >= 16) score++;

        // --- Character class diversity ---
        boolean hasUpper  = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower  = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit  = password.chars().anyMatch(Character::isDigit);
        boolean hasSymbol = password.chars().anyMatch(c ->
                !Character.isLetterOrDigit(c));

        int classes = (hasUpper ? 1 : 0) + (hasLower ? 1 : 0)
                    + (hasDigit ? 1 : 0) + (hasSymbol ? 1 : 0);

        if (classes >= 2) score++;
        if (classes >= 3) score++;
        if (classes == 4) score++;

        // --- Penalty: all same character ---
        boolean allSame = password.chars().distinct().count() == 1;
        if (allSame) score = 0;

        // --- Penalty: common sequences (123, abc, password) ---
        String lower = password.toLowerCase();
        if (lower.contains("password") || lower.contains("123456")
                || lower.contains("qwerty") || lower.contains("abcdef")) {
            score = Math.max(0, score - 2);
        }

        // Clamp to 0–4
        score = Math.min(4, Math.max(0, score));

        return Strength.values()[score];
    }

    /**
     * Returns the fill width as a percentage (0.0 – 1.0) for UI progress bars.
     */
    public static double fillRatio(Strength strength) {
        return (strength.level + 1) / 5.0;
    }
}
