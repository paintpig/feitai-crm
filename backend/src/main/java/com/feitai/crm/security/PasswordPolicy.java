package com.feitai.crm.security;

import org.springframework.security.crypto.password.PasswordEncoder;

public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 72;

    private static final String LEGACY_DEFAULT_PASSWORD = new String(new char[]{
            'A', 'd', 'm', 'i', 'n', '@', '1', '2', '3', '4', '5', '6'
    });

    private PasswordPolicy() {
    }

    public static boolean hasValidLength(String password) {
        return password != null
                && password.length() >= MIN_LENGTH
                && password.length() <= MAX_LENGTH;
    }

    public static boolean isLegacyDefault(String password) {
        return LEGACY_DEFAULT_PASSWORD.equals(password);
    }

    public static boolean matchesLegacyDefault(
            String encodedPassword,
            PasswordEncoder passwordEncoder) {
        return encodedPassword != null
                && passwordEncoder.matches(LEGACY_DEFAULT_PASSWORD, encodedPassword);
    }
}
