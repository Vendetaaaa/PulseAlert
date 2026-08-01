package com.pulsealert.core.multitenancy;

import com.pulsealert.common.exception.TenantNotFoundException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

@Component
@Order(1)
public class TenantFilter extends OncePerRequestFilter {

    private static final String TENANT_HEADER = "X-Tenant-ID";
    private static final String TENANT_CLAIM = "tenant_id";
    private static final Set<String> EXCLUDED_PREFIXES = Set.of(
            "/actuator/health",
            "/actuator/info",
            "/ws"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (isExcluded(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String tenantId = resolveTenantId(request);
            TenantContext.setTenantId(tenantId);
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private boolean isExcluded(String path) {
        return EXCLUDED_PREFIXES.stream().anyMatch(path::startsWith);
    }

    private String resolveTenantId(HttpServletRequest request) {
        String jwtTenantId = extractTenantFromJwt();
        String headerTenantId = request.getHeader(TENANT_HEADER);

        if (jwtTenantId != null && !jwtTenantId.isBlank()) {
            if (headerTenantId != null && !headerTenantId.isBlank() && !headerTenantId.equals(jwtTenantId)) {
                throw new TenantNotFoundException(
                        "X-Tenant-ID header does not match the authenticated tenant for request: " + request.getRequestURI());
            }
            return jwtTenantId;
        }

        if (headerTenantId != null && !headerTenantId.isBlank()) {
            return headerTenantId;
        }

        throw new TenantNotFoundException("No tenant identifier present on request: " + request.getRequestURI());
    }

    private String extractTenantFromJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            Object claim = jwt.getClaims().get(TENANT_CLAIM);
            return claim != null ? claim.toString() : null;
        }
        return null;
    }
}
