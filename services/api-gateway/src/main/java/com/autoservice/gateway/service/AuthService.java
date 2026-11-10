package com.autoservice.gateway.service;

import com.autoservice.gateway.config.JwtConfig;
import com.autoservice.gateway.config.SecurityProperties;
import com.autoservice.gateway.dto.request.LoginRequest;
import com.autoservice.gateway.dto.response.TokenResponse;
import com.autoservice.gateway.dto.response.UserResponse;
import com.autoservice.gateway.exception.BadLoginException;
import com.autoservice.gateway.security.Role;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UserDetailsRepositoryReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AuthService {

    private final SecurityProperties properties;
    private final JwtEncoder jwtEncoder;
    private final UserDetailsRepositoryReactiveAuthenticationManager authenticationManager;
    private final Map<String, SecurityProperties.UserAccount> accounts;

    public AuthService(SecurityProperties properties, JwtEncoder jwtEncoder,
                       ReactiveUserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.jwtEncoder = jwtEncoder;
        this.authenticationManager = new UserDetailsRepositoryReactiveAuthenticationManager(userDetailsService);
        this.authenticationManager.setPasswordEncoder(passwordEncoder);
        this.accounts = properties.users().stream()
                .collect(Collectors.toMap(SecurityProperties.UserAccount::username, Function.identity()));
    }

    public Mono<TokenResponse> login(LoginRequest request) {
        String username = request.username().trim();
        return authenticationManager
                .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, request.password()))
                .map(Authentication::getName)
                .map(accounts::get)
                .map(this::issue)
                .doOnNext(token -> log.info("User '{}' logged in with role(s) {}", username, token.user().roles()))
                .onErrorMap(BadCredentialsException.class, ex -> {
                    log.warn("Failed login attempt for user '{}'", username);
                    return new BadLoginException();
                });
    }

    public UserResponse me(Jwt jwt) {
        return new UserResponse(jwt.getSubject(), jwt.getClaimAsString(JwtConfig.NAME_CLAIM),
                jwt.getClaimAsStringList(JwtConfig.ROLES_CLAIM), jwt.getExpiresAt());
    }

    private TokenResponse issue(SecurityProperties.UserAccount account) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.jwt().ttl());
        List<String> roles = account.roles().stream().map(Role::name).sorted().toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.jwt().issuer())
                .subject(account.username())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(JwtConfig.NAME_CLAIM, account.fullName())
                .claim(JwtConfig.ROLES_CLAIM, roles)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(JwtConfig.ALGORITHM).build(), claims))
                .getTokenValue();

        return new TokenResponse(token, "Bearer", properties.jwt().ttl().toSeconds(), expiresAt,
                new UserResponse(account.username(), account.fullName(), roles, expiresAt));
    }
}
