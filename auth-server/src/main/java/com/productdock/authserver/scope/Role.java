package com.productdock.authserver.scope;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static com.productdock.authserver.scope.Scopes.ADMIN_MODERATE;
import static com.productdock.authserver.scope.Scopes.FEEDBACK_WRITE;
import static com.productdock.authserver.scope.Scopes.SCHEDULE_READ;

public enum Role {

    ATTENDEE(SCHEDULE_READ, FEEDBACK_WRITE),
    ORGANIZER(ADMIN_MODERATE);

    private final Set<String> scopes;

    Role(String... scopes) {
        this.scopes = Set.of(scopes);
    }

    public static Set<String> scopesOf(Authentication user) {
        Set<String> authorities = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        return Arrays.stream(values())
                .filter(role -> authorities.contains("ROLE_" + role.name()))
                .flatMap(role -> role.scopes.stream())
                .collect(Collectors.toSet());
    }
}
