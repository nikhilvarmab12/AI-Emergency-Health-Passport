package com.ehp.backend.emergency.util;

import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyTokenGeneratorTest {

    @Test
    void generateTokenReturnsNonNullNonEmptyString() {
        String token = EmergencyTokenGenerator.generateToken();

        assertNotNull(token);
        assertFalse(token.isEmpty());
    }

    @Test
    void generateTokenUsesOnlyUrlSafeBase64Characters() {
        String token = EmergencyTokenGenerator.generateToken();

        assertTrue(token.matches("[A-Za-z0-9_-]+"));
    }

    @Test
    void generateTokenHasNoPaddingCharacters() {
        String token = EmergencyTokenGenerator.generateToken();

        assertFalse(token.contains("="));
    }

    @Test
    void generateTokenDecodesToExactly32Bytes() {
        String token = EmergencyTokenGenerator.generateToken();

        byte[] decoded = Base64.getUrlDecoder().decode(token);

        assertEquals(32, decoded.length);
    }

    @Test
    void generateTokenProducesDistinctValues() {
        Set<String> tokens = new HashSet<>();

        for (int i = 0; i < 10; i++) {
            tokens.add(EmergencyTokenGenerator.generateToken());
        }

        assertEquals(10, tokens.size());
        assertNotEquals(
                EmergencyTokenGenerator.generateToken(),
                EmergencyTokenGenerator.generateToken()
        );
    }
}
