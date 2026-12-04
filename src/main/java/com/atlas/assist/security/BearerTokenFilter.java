package com.atlas.assist.security;

import com.atlas.assist.config.SecurityProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves the tenant from a bearer token. Only /api/** is protected; Swagger UI and health stay open.
 * Tokens are compared in constant time and are never logged.
 */
@Component
public class BearerTokenFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final SecurityProperties properties;
    private final ObjectMapper objectMapper;

    public BearerTokenFilter(SecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<String> tenant = resolveTenant(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (tenant.isEmpty()) {
            reject(response);
            return;
        }
        TenantContext.set(tenant.get());
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private Optional<String> resolveTenant(String header) {
        if (header == null || !header.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return Optional.empty();
        }
        byte[] presented = header.substring(PREFIX.length()).trim().getBytes(StandardCharsets.UTF_8);
        String matched = null;
        for (SecurityProperties.TokenEntry entry : properties.tokens()) {
            if (MessageDigest.isEqual(presented, entry.token().getBytes(StandardCharsets.UTF_8))) {
                matched = entry.tenantId();
            }
        }
        return Optional.ofNullable(matched);
    }

    private void reject(HttpServletResponse response) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", "Unauthorized");
        body.put("status", 401);
        body.put("code", "UNAUTHORIZED");
        body.put("detail", "A valid bearer token is required");
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType("application/problem+json");
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
