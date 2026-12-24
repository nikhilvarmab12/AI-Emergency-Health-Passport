package com.ehp.backend.common.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigTest {

    @Test
    void localDevelopmentOriginIsAllowedAndOtherOriginsAreRejected() {
        CorsConfiguration cors = corsConfiguration("http://localhost:5173");

        assertEquals("http://localhost:5173", cors.checkOrigin("http://localhost:5173"));
        assertNull(cors.checkOrigin("http://127.0.0.1:5173"));
        assertNull(cors.checkOrigin("https://unconfigured.example"));
        assertTrue(cors.getAllowCredentials());
        assertTrue(cors.getAllowedMethods().containsAll(
                List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
        ));
        assertEquals(List.of("*"), cors.getAllowedHeaders());
        assertFalse(cors.getAllowedOrigins().contains("*"));
    }

    @Test
    void configuredOriginIsAllowedWithoutAllowingUnconfiguredOrigins() {
        CorsConfiguration cors = corsConfiguration(
                "https://portal.example.test, https://api-client.example.test");

        assertEquals(
                "https://portal.example.test",
                cors.checkOrigin("https://portal.example.test"));
        assertNull(cors.checkOrigin("https://unconfigured.example"));
        assertTrue(cors.getAllowCredentials());
    }

    @Test
    void blankMalformedAndWildcardOriginConfigurationFailsClosed() {
        assertThrows(IllegalArgumentException.class, () -> corsConfiguration(""));
        assertThrows(IllegalArgumentException.class,
                () -> corsConfiguration("https://portal.example.test/path"));
        assertThrows(IllegalArgumentException.class,
                () -> corsConfiguration("https://*.example.test"));
    }

    @Test
    void unauthenticatedRequestsReceiveUnauthorizedStatus() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new SecurityConfig(null, new InMemoryRateLimitFilter(), "http://localhost:5173")
                .apiAuthenticationEntryPoint()
                .commence(
                        new MockHttpServletRequest(),
                        response,
                        new InsufficientAuthenticationException("Authentication required"));

        assertEquals(401, response.getStatus());
    }

    private CorsConfiguration corsConfiguration(String allowedOrigins) {
        CorsConfigurationSource source = new SecurityConfig(
                null,
                new InMemoryRateLimitFilter(),
                allowedOrigins
        ).corsConfigurationSource();
        return source.getCorsConfiguration(
                new MockHttpServletRequest("GET", "/api/v1/emergency/access/token"));
    }
}
