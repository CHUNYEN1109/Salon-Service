package com.salon.auth;

import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantMembershipResolver;
import com.salon.tenant.TenantScope;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs after JWT authentication: maps the token's {@code sub} to an active staff row, adds the
 * staff role as an authority ({@code ROLE_OWNER}, ...) and binds the {@link TenantContext} for the
 * rest of the request. Callers without an active staff row stay authenticated but get no role, so
 * tenant endpoints answer 403 while onboarding remains reachable.
 */
class TenantContextFilter extends OncePerRequestFilter {

    private final TenantMembershipResolver memberships;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    TenantContextFilter(TenantMembershipResolver memberships) {
        this.memberships = memberships;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!(contextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token)) {
            chain.doFilter(request, response);
            return;
        }
        var tenant = memberships.resolve(token.getToken().getSubject());
        if (tenant.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }
        contextHolder.setContext(withRole(token, tenant.get()));
        continueAs(tenant.get(), request, response, chain);
    }

    private SecurityContext withRole(JwtAuthenticationToken token, TenantContext tenant) {
        List<GrantedAuthority> authorities = new ArrayList<>(token.getAuthorities());
        authorities.add(new SimpleGrantedAuthority(tenant.role().authority()));
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(new JwtAuthenticationToken(token.getToken(), authorities, token.getName()));
        return context;
    }

    private static void continueAs(TenantContext tenant, HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        try {
            TenantScope.callAs(tenant, () -> {
                chain.doFilter(request, response);
                return null;
            });
        } catch (ServletException | IOException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }
}
