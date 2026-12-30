package dev.kerti.sketches.patient.model;

public final class Pid {

    private Pid() {}

    public static String of(long number) {
        String digits = "%07d".formatted(number);
        return "P" + digits + checkDigit(digits);
    }

    // Luhn algo
    private static int checkDigit(String digits) {
        int sum = 0;
        boolean shouldDouble = true;

        // right to left, doubling every second digit
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = Character.getNumericValue(digits.charAt(i));
            if (shouldDouble) {
                digit = doubleDigit(digit);
            }
            sum += digit;
            shouldDouble = !shouldDouble;
        }

        int remainder = sum % 10;
        return remainder == 0 ? 0 : 10 - remainder;
    }

    private static int doubleDigit(int digit) {
        int doubled = digit * 2;
        return doubled > 9 ? doubled - 9 : doubled;
    }
}
