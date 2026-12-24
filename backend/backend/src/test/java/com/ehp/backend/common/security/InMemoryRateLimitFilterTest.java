package com.ehp.backend.common.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRateLimitFilterTest {

    @Test
    void allowsRequestsWithinLoginLimit() throws Exception {
        InMemoryRateLimitFilter filter = filterAt(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger passedThrough = new AtomicInteger();

        for (int i = 0; i < 10; i++) {
            MockHttpServletResponse response = invoke(filter, "/api/v1/auth/login", "POST", "192.0.2.10", passedThrough);
            assertEquals(200, response.getStatus());
        }

        assertEquals(10, passedThrough.get());
    }

    @Test
    void blocksRepeatedLoginRequestsWithGeneric429Response() throws Exception {
        InMemoryRateLimitFilter filter = filterAt(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger passedThrough = new AtomicInteger();
        for (int i = 0; i < 10; i++) {
            invoke(filter, "/api/v1/auth/login", "POST", "192.0.2.11", passedThrough);
        }

        MockHttpServletResponse limited = invoke(
                filter, "/api/v1/auth/login", "POST", "192.0.2.11", passedThrough);

        assertEquals(429, limited.getStatus());
        assertTrue(limited.getContentType().startsWith("application/json"));
        assertTrue(limited.getContentAsString().contains("Too many requests"));
        assertTrue(limited.getHeader("Retry-After") != null);
        assertEquals(10, passedThrough.get());
    }

    @Test
    void appliesSeparateLimitsToOtpAndEmergencyAccess() throws Exception {
        InMemoryRateLimitFilter filter = filterAt(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger passedThrough = new AtomicInteger();

        for (int i = 0; i < 3; i++) {
            invoke(filter, "/api/v1/auth/send-otp", "POST", "192.0.2.12", passedThrough);
        }
        assertEquals(429, invoke(filter, "/api/v1/auth/send-otp", "POST", "192.0.2.12", passedThrough).getStatus());

        for (int i = 0; i < 5; i++) {
            invoke(filter, "/api/v1/auth/verify-otp", "POST", "192.0.2.12", passedThrough);
        }
        assertEquals(429, invoke(filter, "/api/v1/auth/verify-otp", "POST", "192.0.2.12", passedThrough).getStatus());

        for (int i = 0; i < 60; i++) {
            invoke(filter, "/api/v1/emergency/access/sample", "GET", "192.0.2.12", passedThrough);
        }
        assertEquals(429, invoke(filter, "/api/v1/emergency/access/sample", "GET", "192.0.2.12", passedThrough).getStatus());
    }

    @Test
    void limitsRepeatedRegistrationAttemptsToTheOtpSendWindow() throws Exception {
        InMemoryRateLimitFilter filter = filterAt(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger passedThrough = new AtomicInteger();

        for (int i = 0; i < 3; i++) {
            assertEquals(200, invoke(
                    filter, "/api/v1/auth/register", "POST", "192.0.2.14", passedThrough).getStatus());
        }

        assertEquals(429, invoke(
                filter, "/api/v1/auth/register", "POST", "192.0.2.14", passedThrough).getStatus());
        assertEquals(3, passedThrough.get());
    }

    @Test
    void registrationAndExplicitResendShareTheOtpSendWindow() throws Exception {
        InMemoryRateLimitFilter filter = filterAt(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger passedThrough = new AtomicInteger();

        assertEquals(200, invoke(
                filter, "/api/v1/auth/send-otp", "POST", "192.0.2.15", passedThrough).getStatus());
        assertEquals(200, invoke(
                filter, "/api/v1/auth/register", "POST", "192.0.2.15", passedThrough).getStatus());
        assertEquals(200, invoke(
                filter, "/api/v1/auth/send-otp", "POST", "192.0.2.15", passedThrough).getStatus());
        assertEquals(429, invoke(
                filter, "/api/v1/auth/register", "POST", "192.0.2.15", passedThrough).getStatus());
        assertEquals(3, passedThrough.get());
    }

    @Test
    void resetsWindowAfterItsDuration() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitFilter filter = new InMemoryRateLimitFilter(clock);
        AtomicInteger passedThrough = new AtomicInteger();
        for (int i = 0; i < 10; i++) {
            invoke(filter, "/api/v1/auth/login", "POST", "192.0.2.13", passedThrough);
        }
        assertEquals(429, invoke(filter, "/api/v1/auth/login", "POST", "192.0.2.13", passedThrough).getStatus());

        clock.advanceMillis(60_000);
        assertEquals(200, invoke(filter, "/api/v1/auth/login", "POST", "192.0.2.13", passedThrough).getStatus());
    }

    private InMemoryRateLimitFilter filterAt(Instant instant) {
        return new InMemoryRateLimitFilter(Clock.fixed(instant, ZoneOffset.UTC));
    }

    private MockHttpServletResponse invoke(
            InMemoryRateLimitFilter filter,
            String path,
            String method,
            String remoteAddress,
            AtomicInteger passedThrough) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(remoteAddress);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> passedThrough.incrementAndGet();
        filter.doFilter(request, response, chain);
        return response;
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        private void advanceMillis(long millis) {
            now = now.plusMillis(millis);
        }

        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
