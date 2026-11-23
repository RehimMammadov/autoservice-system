package com.autoservice.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitConfigTest {

    private final KeyResolver resolver = new RateLimitConfig().userKeyResolver();

    @Test
    void limitsASignedInUserByName() {
        Principal cashier = new UsernamePasswordAuthenticationToken("cashier", null);
        ServerWebExchange exchange = exchange("10.0.0.5").mutate().principal(Mono.just(cashier)).build();

        assertThat(resolver.resolve(exchange).block()).isEqualTo("user:cashier");
    }

    @Test
    void limitsAnAnonymousRequestByTheRemoteAddressAndIgnoresForwardedHeaders() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/api/auth/login")
                .header("X-Forwarded-For", "1.2.3.4")
                .remoteAddress(new InetSocketAddress("10.0.0.7", 51000)));

        assertThat(resolver.resolve(exchange).block()).isEqualTo("ip:10.0.0.7");
    }

    private MockServerWebExchange exchange(String address) {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/api/parts")
                .remoteAddress(new InetSocketAddress(address, 50000)));
    }
}
