package com.autoservice.gateway.web;

import com.autoservice.gateway.config.RateLimitProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class LoginRateLimitFilter implements WebFilter, Ordered {

    public static final String LOGIN_PATH = "/api/auth/login";
    private static final String KEY_PREFIX = "autoservice:login-failures:";

    private final ReactiveStringRedisTemplate redis;
    private final RateLimitProperties properties;
    private final ProblemResponseWriter writer;

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (exchange.getRequest().getMethod() != HttpMethod.POST
                || !LOGIN_PATH.equals(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }
        String key = KEY_PREFIX + ClientAddress.of(exchange);
        return failures(key).flatMap(failures -> failures >= properties.loginAttempts()
                ? blocked(exchange, key)
                : chain.filter(exchange).then(Mono.defer(() -> remember(exchange, key))));
    }

    private Mono<Long> failures(String key) {
        return redis.opsForValue().get(key)
                .map(Long::parseLong)
                .defaultIfEmpty(0L)
                .onErrorResume(ex -> {
                    log.warn("Redis is not available, login attempts are not limited: {}", ex.getMessage());
                    return Mono.just(0L);
                });
    }

    private Mono<Void> remember(ServerWebExchange exchange, String key) {
        HttpStatusCode status = exchange.getResponse().getStatusCode();
        Mono<?> update;
        if (status != null && status.value() == HttpStatus.UNAUTHORIZED.value()) {
            update = redis.opsForValue().increment(key)
                    .flatMap(count -> count == 1 ? redis.expire(key, properties.loginWindow()) : Mono.just(true));
        } else if (status == null || status.is2xxSuccessful()) {
            update = redis.delete(key);
        } else {
            update = Mono.empty();
        }
        return update.then().onErrorResume(ex -> Mono.empty());
    }

    private Mono<Void> blocked(ServerWebExchange exchange, String key) {
        return redis.getExpire(key)
                .defaultIfEmpty(properties.loginWindow())
                .onErrorReturn(properties.loginWindow())
                .flatMap(left -> {
                    long seconds = Math.max(1, left.isNegative() || left.isZero()
                            ? properties.loginWindow().toSeconds() : left.toSeconds());
                    log.warn("Login blocked for {}: too many failed attempts, {} s left", ClientAddress.of(exchange),
                            seconds);
                    exchange.getResponse().getHeaders().set("Retry-After", String.valueOf(seconds));
                    return writer.write(exchange, HttpStatus.TOO_MANY_REQUESTS, "Too many login attempts",
                            "Too many failed logins from this address, try again in " + seconds + " s");
                });
    }
}
