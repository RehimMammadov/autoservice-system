package com.autoservice.gateway.security;

import com.autoservice.gateway.web.ProblemResponseWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.security.Principal;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityErrorHandler implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

    private final ProblemResponseWriter writer;

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        boolean invalidToken = ex instanceof InvalidBearerTokenException;
        exchange.getResponse().getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, invalidToken
                ? "Bearer error=\"invalid_token\""
                : "Bearer");
        String detail = invalidToken
                ? "Access token is invalid or expired, log in again"
                : "Authentication required: send header Authorization: Bearer <token>";
        log.warn("401 {} {}: {}", exchange.getRequest().getMethod(), exchange.getRequest().getPath(), ex.getMessage());
        return writer.write(exchange, HttpStatus.UNAUTHORIZED, "Unauthorized", detail);
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException ex) {
        String action = exchange.getRequest().getMethod() + " " + exchange.getRequest().getPath();
        return exchange.getPrincipal()
                .map(principal -> describe(principal) + " is not allowed to " + action)
                .defaultIfEmpty("Access to " + action + " is denied")
                .flatMap(detail -> {
                    log.warn("403 {}", detail);
                    return writer.write(exchange, HttpStatus.FORBIDDEN, "Forbidden", detail);
                });
    }

    private String describe(Principal principal) {
        if (principal instanceof Authentication authentication) {
            String roles = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(authority -> authority.replaceFirst("^ROLE_", ""))
                    .sorted()
                    .collect(Collectors.joining(", "));
            return "User '" + authentication.getName() + "' with role(s) [" + roles + "]";
        }
        return "User '" + principal.getName() + "'";
    }
}
