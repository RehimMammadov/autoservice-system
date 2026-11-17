package com.autoservice.gateway.config;

import com.autoservice.common.messaging.MessageHeaders;
import com.autoservice.gateway.security.BearerTokenConverter;
import com.autoservice.gateway.security.Role;
import com.autoservice.gateway.security.SecurityErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static com.autoservice.gateway.security.Role.ADMIN;
import static com.autoservice.gateway.security.Role.CASHIER;
import static com.autoservice.gateway.security.Role.MECHANIC;
import static com.autoservice.gateway.security.Role.WAREHOUSE;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                  SecurityErrorHandler errorHandler,
                                                  Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtAuthenticationConverter) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .cors(Customizer.withDefaults())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler)
                        .bearerTokenConverter(new BearerTokenConverter())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/webjars/**").permitAll()
                        .pathMatchers("/actuator/**").hasRole(ADMIN.name())

                        .pathMatchers(BearerTokenConverter.WEBSOCKET_PATH, BearerTokenConverter.WEBSOCKET_PATH + "/**").authenticated()

                        .pathMatchers(HttpMethod.POST, "/api/reception/visits/*/release").hasAnyRole(roles(ADMIN, CASHIER))
                        .pathMatchers(HttpMethod.GET, "/api/reception/clients/overview", "/api/reception/clients/*/history").hasRole(ADMIN.name())
                        .pathMatchers(HttpMethod.GET, "/api/reception/cars/overview").hasAnyRole(roles(ADMIN, CASHIER))
                        .pathMatchers(HttpMethod.GET, "/api/reception/**").authenticated()
                        .pathMatchers("/api/reception/**").hasRole(ADMIN.name())

                        .pathMatchers(HttpMethod.GET, "/api/diagnostics/**").authenticated()
                        .pathMatchers("/api/diagnostics/mechanics/**").hasRole(ADMIN.name())
                        .pathMatchers(HttpMethod.POST, "/api/diagnostics/visits/*/approval").hasRole(ADMIN.name())
                        .pathMatchers("/api/diagnostics/**").hasAnyRole(roles(ADMIN, MECHANIC))

                        .pathMatchers(HttpMethod.GET, "/api/parts/**").hasAnyRole(roles(ADMIN, WAREHOUSE, MECHANIC))
                        .pathMatchers(HttpMethod.POST, "/api/parts/requests").hasAnyRole(roles(ADMIN, WAREHOUSE, MECHANIC))
                        .pathMatchers(HttpMethod.DELETE, "/api/parts/requests/*").hasAnyRole(roles(ADMIN, WAREHOUSE, MECHANIC))
                        .pathMatchers("/api/parts/**").hasAnyRole(roles(ADMIN, WAREHOUSE))

                        .pathMatchers("/api/billing/dead-letters/**").hasRole(ADMIN.name())
                        .pathMatchers("/api/billing/**").hasAnyRole(roles(ADMIN, CASHIER))

                        .pathMatchers("/api/notifications/staff", "/api/notifications/staff/**").authenticated()
                        .pathMatchers("/api/notifications/**").hasRole(ADMIN.name())

                        .anyExchange().authenticated())
                .build();
    }

    private static String[] roles(Role... roles) {
        return Arrays.stream(roles).map(Role::name).toArray(String[]::new);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    MapReactiveUserDetailsService userDetailsService(SecurityProperties properties, PasswordEncoder passwordEncoder) {
        List<UserDetails> users = properties.users().stream()
                .map(account -> User.withUsername(account.username())
                        .password(account.password().startsWith("{")
                                ? account.password()
                                : passwordEncoder.encode(account.password()))
                        .roles(roles(account.roles().toArray(Role[]::new)))
                        .build())
                .toList();
        return new MapReactiveUserDetailsService(users);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, MessageHeaders.CORRELATION_ID));
        cors.setExposedHeaders(List.of(MessageHeaders.CORRELATION_ID, HttpHeaders.CONTENT_DISPOSITION));
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
