package com.autoservice.gateway.config;

import com.autoservice.gateway.security.Role;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;

@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        List<String> allowedOrigins,
        Jwt jwt,
        List<UserAccount> users
) {

    private static final int MIN_SECRET_BYTES = 32;

    public SecurityProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        users = users == null ? List.of() : List.copyOf(users);
        if (jwt == null || jwt.secret() == null
                || jwt.secret().getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " characters long");
        }
        if (users.isEmpty()) {
            throw new IllegalStateException("At least one user must be configured in app.security.users");
        }
        users.stream()
                .filter(user -> user.password() == null || user.password().isBlank())
                .findFirst()
                .ifPresent(user -> {
                    throw new IllegalStateException("Password of user '" + user.username() + "' is not set");
                });
    }

    public record Jwt(String secret, String issuer, Duration ttl) {

        public Jwt {
            issuer = issuer == null || issuer.isBlank() ? "autoservice-gateway" : issuer;
            ttl = ttl == null ? Duration.ofHours(8) : ttl;
        }
    }

    public record UserAccount(String username, String password, String fullName, Set<Role> roles) {

        public UserAccount {
            roles = roles == null ? Set.of() : Set.copyOf(roles);
        }
    }
}
