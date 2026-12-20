package com.example.wc_virtual_card_service.service;

import java.util.concurrent.ThreadLocalRandom;

public final class CardNumberGenerator {

    private CardNumberGenerator() {
    }

    public static String generate(String cardType) {
        String prefix = "credit".equalsIgnoreCase(cardType) ? "5" : "4";
        StringBuilder digits = new StringBuilder(prefix);
        for (int i = 0; i < 14; i++) {
            digits.append(ThreadLocalRandom.current().nextInt(10));
        }
        digits.append(luhnCheckDigit(digits.toString()));
        return digits.toString();
    }

    static int luhnCheckDigit(String partial) {
        int sum = 0;
        boolean doubleDigit = true;
        for (int i = partial.length() - 1; i >= 0; i--) {
            int digit = partial.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return (10 - (sum % 10)) % 10;
    }
}
