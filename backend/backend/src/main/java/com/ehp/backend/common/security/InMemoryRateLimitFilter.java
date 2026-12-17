package com.ehp.backend.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A small, per-process fixed-window limiter for sensitive public endpoints.
 * Use the socket peer address rather than untrusted forwarding headers.
 */
@Component
public class InMemoryRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_BUCKETS = 50_000;
    private static final int CLEANUP_INTERVAL = 256;
    private static final String TOO_MANY_REQUESTS =
            "Too many requests. Please try again later.";

    private final ConcurrentHashMap<String, RequestWindow> windows =
            new ConcurrentHashMap<>();
    private final AtomicLong requestCount = new AtomicLong();
    private final Clock clock;

    public InMemoryRateLimitFilter() {
        this(Clock.systemUTC());
    }

    InMemoryRateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Policy policy = policyFor(request);
        if (policy == null) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = clock.millis();
        cleanupIfNeeded(now);
        String source = request.getRemoteAddr() == null
                ? "unknown"
                : request.getRemoteAddr();
        String key = policy.name() + ':' + source;

        if (!isAllowed(key, policy, now)) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Retry-After", Long.toString(
                    Math.max(1, (policy.windowMillis + 999) / 1000)));
            response.getWriter().write(
                    "{\"success\":false,\"message\":\"" + TOO_MANY_REQUESTS + "\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isAllowed(String key, Policy policy, long now) {
        AtomicBoolean allowed = new AtomicBoolean();
        windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.windowStartedAt >= policy.windowMillis) {
                if (current == null && windows.size() >= MAX_BUCKETS) {
                    return null;
                }
                allowed.set(true);
                return new RequestWindow(now, 1, policy.windowMillis);
            }
            if (current.requestCount < policy.maxRequests) {
                current.requestCount++;
                allowed.set(true);
            }
            return current;
        });
        return allowed.get();
    }

    private void cleanupIfNeeded(long now) {
        if (requestCount.incrementAndGet() % CLEANUP_INTERVAL == 0) {
            windows.entrySet().removeIf(entry ->
                    now - entry.getValue().windowStartedAt >= entry.getValue().windowMillis);
        }
    }

    private Policy policyFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        if ("POST".equals(request.getMethod()) && "/api/v1/auth/login".equals(path)) {
            return Policy.LOGIN;
        }
        if ("POST".equals(request.getMethod())
                && ("/api/v1/auth/register".equals(path)
                || "/api/v1/auth/send-otp".equals(path))) {
            return Policy.OTP_SEND;
        }
        if ("POST".equals(request.getMethod()) && "/api/v1/auth/verify-otp".equals(path)) {
            return Policy.OTP_VERIFY;
        }
        if ("GET".equals(request.getMethod())
                && path.startsWith("/api/v1/emergency/access/")) {
            return Policy.EMERGENCY_ACCESS;
        }
        return null;
    }

    private enum Policy {
        LOGIN(10, 60_000),
        OTP_SEND(3, 15 * 60_000),
        OTP_VERIFY(5, 10 * 60_000),
        EMERGENCY_ACCESS(60, 60_000);

        private final int maxRequests;
        private final long windowMillis;

        Policy(int maxRequests, long windowMillis) {
            this.maxRequests = maxRequests;
            this.windowMillis = windowMillis;
        }
    }

    private static final class RequestWindow {
        private final long windowStartedAt;
        private final long windowMillis;
        private int requestCount;

        private RequestWindow(long windowStartedAt, int requestCount, long windowMillis) {
            this.windowStartedAt = windowStartedAt;
            this.requestCount = requestCount;
            this.windowMillis = windowMillis;
        }
    }
}
