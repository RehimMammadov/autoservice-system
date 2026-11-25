package com.autoservice.gateway.web;

import com.autoservice.common.messaging.MessageHeaders;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserContextFilter implements GlobalFilter, Ordered {

    private static final String ANONYMOUS = "anonymous";

    private final ProblemResponseWriter writer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startedAt = System.nanoTime();
        return exchange.getPrincipal()
                .filter(Authentication.class::isInstance)
                .cast(Authentication.class)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(user -> {
                    ServerWebExchange forwarded = withUserHeaders(exchange, user);
                    String username = user.map(Authentication::getName).orElse(ANONYMOUS);
                    return chain.filter(forwarded)
                            .onErrorResume(ConnectException.class, ex -> unavailable(forwarded, ex))
                            .doFinally(signal -> log.info("{} {} -> {} [{}] user={} {} ms correlationId={}",
                                    forwarded.getRequest().getMethod(),
                                    forwarded.getRequest().getPath(),
                                    forwarded.getResponse().getStatusCode(),
                                    routeId(forwarded),
                                    username,
                                    (System.nanoTime() - startedAt) / 1_000_000,
                                    CorrelationIdFilter.of(forwarded)));
                });
    }

    private ServerWebExchange withUserHeaders(ServerWebExchange exchange, Optional<Authentication> user) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(MessageHeaders.USER_NAME);
                    headers.remove(MessageHeaders.USER_ROLES);
                    user.ifPresent(authentication -> {
                        headers.set(MessageHeaders.USER_NAME, authentication.getName());
                        headers.set(MessageHeaders.USER_ROLES, roles(authentication));
                    });
                })
                .build();
        return exchange.mutate().request(request).build();
    }

    private Mono<Void> unavailable(ServerWebExchange exchange, ConnectException ex) {
        String service = routeId(exchange);
        log.error("{} is unavailable: {}", service, ex.getMessage());
        return writer.write(exchange, HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable",
                service + " is not reachable, try again later");
    }

    private String roles(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.replaceFirst("^ROLE_", ""))
                .sorted()
                .collect(Collectors.joining(","));
    }

    private String routeId(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route == null ? "unknown" : route.getId();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
