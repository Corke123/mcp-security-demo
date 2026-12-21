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

    public static final Set<String> OIDC_SCOPES = Set.of("openid", "profile");
    public static final Set<String> ALL_RESOURCE_SCOPES = Set.of("schedule:read", "feedback:write", "admin:moderate");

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

            Set<String> roleAllowedScopes = resourceScopesFor(principal);

            Set<String> requestedResourceScopes = context.getAuthorizedScopes().stream()
                    .filter(ALL_RESOURCE_SCOPES::contains)
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            Set<String> effectiveRequested = requestedResourceScopes.isEmpty()
                    ? Set.of("schedule:read")
                    : requestedResourceScopes;

            Set<String> finalScopes = effectiveRequested.stream()
                    .filter(roleAllowedScopes::contains)
                    .collect(Collectors.toCollection(LinkedHashSet::new));

            context.getClaims().claim("scope", finalScopes);
        };
    }

    public static Set<String> resourceScopesFor(Authentication principal) {
        Set<String> roles = principal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        Set<String> allowed = new LinkedHashSet<>();
        if (roles.contains(ROLE_PREFIX + ROLE_ATTENDEE)) {
            allowed.add("schedule:read");
            allowed.add("feedback:write");
        }
        if (roles.contains(ROLE_PREFIX + ROLE_ORGANIZER)) {
            allowed.add("admin:moderate");
        }
        return allowed;
    }
}
