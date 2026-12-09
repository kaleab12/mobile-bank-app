package com.bank.mobileapp.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

// Sliding window: at most N requests per minute per IP and per kind of endpoint.
// NOT a @Component on purpose: it is created in SecurityConfiguration, so Spring Boot
// does not also register it a second time in the servlet chain.
// In-memory, so it works for a single server instance only.
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;
    private static final int SWEEP_THRESHOLD = 10_000;

    private final int authLimit;
    private final int transferLimit;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final AtomicLong lastSweep = new AtomicLong();

    public RateLimitFilter(int authLimit, int transferLimit) {
        this.authLimit = Math.max(1, authLimit);
        this.transferLimit = Math.max(1, transferLimit);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String bucket;
        int limit;
        if (path.startsWith("/api/auth/")) {
            bucket = "auth";
            limit = authLimit;
        } else if (path.equals("/api/account/transfer")
                || path.startsWith("/api/account/interbank/")
                || path.startsWith("/api/account/airtime")) {
            bucket = "transfer";
            limit = transferLimit;
        } else {
            filterChain.doFilter(request, response);
            return;
        }

        // getRemoteAddr is the real connection address. We do not trust X-Forwarded-For here,
        // because any client can fake it. Behind a load balancer, configure Tomcat's remote IP
        // handling with the trusted proxy addresses instead (see README, deployment notes).
        String key = bucket + ":" + request.getRemoteAddr();
        long now = System.currentTimeMillis();
        Deque<Long> window = hits.computeIfAbsent(key, k -> new ArrayDeque<>());

        boolean allowed;
        long retryAfterSeconds = 0;
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_MS) {
                window.pollFirst();
            }
            if (window.size() >= limit) {
                allowed = false;
                retryAfterSeconds = (WINDOW_MS - (now - window.peekFirst()) + 999) / 1000;
            } else {
                window.addLast(now);
                allowed = true;
            }
        }

        // cleanup: at most once per minute, so a flood of different IPs
        // cannot make every request scan the whole map
        long last = lastSweep.get();
        if (hits.size() > SWEEP_THRESHOLD && now - last >= WINDOW_MS && lastSweep.compareAndSet(last, now)) {
            hits.values().removeIf(q -> {
                synchronized (q) {
                    return q.isEmpty() || now - q.peekLast() >= WINDOW_MS;
                }
            });
        }

        if (!allowed) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.setContentType("application/json");
            response.getWriter().write("{\"message\":\"too many requests, try again later\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}