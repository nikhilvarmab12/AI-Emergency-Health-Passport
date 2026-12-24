package com.ehp.backend.emergency.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyTokenHasherTest {

    @Test
    void hashTokenMatchesSha256ForTheSameRawToken() {
        String firstHash = EmergencyTokenHasher.hashToken("raw-qr-token");
        String secondHash = EmergencyTokenHasher.hashToken("raw-qr-token");

        assertEquals(firstHash, secondHash);
        assertEquals(
                "9e537aae5bd8513d4a869e960e12a8bb3282fa379ab65cbbf145485f7bf23456",
                firstHash
        );
    }

    @Test
    void hashTokenReturnsDifferentHashesForDifferentRawTokens() {
        String firstHash = EmergencyTokenHasher.hashToken("first-qr-token");
        String secondHash = EmergencyTokenHasher.hashToken("second-qr-token");

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void hashTokenReturns64LowercaseHexadecimalCharacters() {
        String hash = EmergencyTokenHasher.hashToken("raw-qr-token");

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }
}
