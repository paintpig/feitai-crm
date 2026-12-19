package com.feitai.crm.security;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void rejectsMissingSecret() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(new ObjectMapper(), "", 12));
    }

    @Test
    void rejectsShortSecret() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(new ObjectMapper(), "too-short-secret", 12));
    }

    @Test
    void rejectsPublishedExampleSecret() {
        assertThrows(
                IllegalStateException.class,
                () -> new JwtService(
                        new ObjectMapper(),
                        "replace-with-a-long-random-secret",
                        12));
    }
}
