package com.salon.auth;

import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantMembershipResolver;
import jakarta.servlet.DispatcherType;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Stateless JWT resource server. Public: /actuator/health, API docs and /api/public/**.
 * Everything else requires a valid OIDC access token whose audience is checked
 * (spring.security.oauth2.resourceserver.jwt.audiences).
 *
 * <p>The tenant is resolved from the database ({@link TenantContextFilter}), not from a token claim.
 * {@code /api/onboarding/**} only needs a valid token; every other {@code /api/**} endpoint needs an
 * active staff membership (any role).
 */
@Configuration
public class SecurityConfig {

    private static final String[] STAFF_ROLES = Arrays.stream(StaffRole.values()).map(Enum::name).toArray(String[]::new);

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, TenantMembershipResolver memberships,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Spring Security authorizes every dispatch. Let Boot's ERROR dispatch to /error through,
                // otherwise any error on a public URL (404, 400, 500) is turned into a misleading 401.
                // The original request was already authorized, so this does not open anything new.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/actuator/health/**").permitAll()
                .requestMatchers("/api/public/**", "/api/openapi/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers("/api/onboarding/**").authenticated()
                .requestMatchers("/api/**").hasAnyRole(STAFF_ROLES)
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
            .exceptionHandling(e -> e.accessDeniedHandler(problemDetailAccessDenied(exceptionResolver)))
            .addFilterAfter(new TenantContextFilter(memberships), AnonymousAuthenticationFilter.class);
        return http.build();
    }

    /** Renders 403s through the global {@code @RestControllerAdvice} so they are RFC 9457 ProblemDetails. */
    private static AccessDeniedHandler problemDetailAccessDenied(HandlerExceptionResolver exceptionResolver) {
        return (request, response, exception) -> exceptionResolver.resolveException(request, response, null, exception);
    }
}
