package com.autoservice.gateway.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public class BearerTokenConverter implements ServerAuthenticationConverter {

    public static final String WEBSOCKET_PATH = "/ws";
    public static final String TOKEN_PARAMETER = "access_token";

    private final ServerBearerTokenAuthenticationConverter headerOnly = new ServerBearerTokenAuthenticationConverter();
    private final ServerBearerTokenAuthenticationConverter headerOrQuery = new ServerBearerTokenAuthenticationConverter();

    public BearerTokenConverter() {
        headerOrQuery.setAllowUriQueryParameter(true);
    }

    @Override
    public Mono<Authentication> convert(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        boolean websocket = path.equals(WEBSOCKET_PATH) || path.startsWith(WEBSOCKET_PATH + "/");
        return websocket ? headerOrQuery.convert(exchange) : headerOnly.convert(exchange);
    }
}
