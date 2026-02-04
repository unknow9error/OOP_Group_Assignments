package kz.aitu.validation;

public final class Validation {
    private Validation() {
    }

    public static String requireNonBlank(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " must be provided");
        }
        return value.trim();
    }

    public static int requirePositive(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }

    public static int requireRange(int value, int minInclusive, int maxInclusive, String field) {
        if (value < minInclusive || value > maxInclusive) {
            throw new IllegalArgumentException(field + " must be in range " + minInclusive + ".." + maxInclusive);
        }
        return value;
    }
}
