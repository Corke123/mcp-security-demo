package com.productdock.authserver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Configuration
public class UsersConfig {

    public static final String ROLE_PREFIX = "ROLE_";

    public static final String ROLE_ATTENDEE = "ATTENDEE";
    public static final String ROLE_ORGANIZER = "ORGANIZER";

    @Bean
    UserDetailsService userDetailsService() {
        UserDetails marko = User.withUsername("marko")
                .password("{noop}marko")
                .roles(ROLE_ATTENDEE)
                .build();

        UserDetails ana = User.withUsername("ana")
                .password("{noop}ana")
                .roles(ROLE_ATTENDEE)
                .build();

        UserDetails admin = User.withUsername("admin")
                .password("{noop}admin")
                .roles(ROLE_ATTENDEE, ROLE_ORGANIZER)
                .build();

        return new InMemoryUserDetailsManager(marko, ana, admin);
    }

    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> jwtScopeCustomizer() {
        return context -> {
            if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
                return;
            }

            Authentication principal = context.getPrincipal();
            if (principal == null) {
                return;
            }

            Set<String> roles = principal.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .collect(Collectors.toSet());

            Set<String> roleAllowedScopes = new LinkedHashSet<>();
            if (roles.contains(ROLE_PREFIX + ROLE_ATTENDEE)) {
                roleAllowedScopes.add("schedule:read");
                roleAllowedScopes.add("feedback:write");
            }
            if (roles.contains(ROLE_PREFIX + ROLE_ORGANIZER)) {
                roleAllowedScopes.add("admin:moderate");
            }

            Set<String> requestedOrAuthorized = context.getAuthorizedScopes().isEmpty()
                    ? context.getRegisteredClient().getScopes()
                    : context.getAuthorizedScopes();

            Set<String> finalScopes = requestedOrAuthorized.isEmpty()
                    ? roleAllowedScopes
                    : requestedOrAuthorized.stream()
                    .filter(roleAllowedScopes::contains)
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            context.getClaims().claim("scope", finalScopes);
        };
    }
}
