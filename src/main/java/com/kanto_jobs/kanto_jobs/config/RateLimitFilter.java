package com.kanto_jobs.kanto_jobs.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Order(1)
public class RateLimitFilter extends OncePerRequestFilter {
    private static final int MAX = 20;
    private static final long WINDOW_MS = 60_000L;
    private final Map<String, long[]> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String path = req.getRequestURI();
        if (path.startsWith("/api/v1/auth/")) {
            String key = req.getRemoteAddr();
            long now = System.currentTimeMillis();
            long[] b = buckets.computeIfAbsent(key, k -> new long[]{now, 0});
            synchronized (b) {
                if (now - b[0] > WINDOW_MS) { b[0] = now; b[1] = 0; }
                if (++b[1] > MAX) {
                    res.setStatus(429);
                    res.getWriter().write("Too many requests");
                    return;
                }
            }
        }
        chain.doFilter(req, res);
    }
}
