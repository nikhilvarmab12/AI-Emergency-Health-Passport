package com.ehp.backend.emergency.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public final class EmergencyTokenHasher {

    private EmergencyTokenHasher() {
    }

    public static String hashToken(String token) {
        Objects.requireNonNull(token, "token must not be null");

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is not available in this Java runtime.",
                    exception
            );
        }
    }
}
