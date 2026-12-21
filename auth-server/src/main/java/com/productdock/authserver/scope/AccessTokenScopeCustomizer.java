package com.productdock.authserver.scope;

import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Puts only resource scopes into the access token, limited to what the user's roles allow.
 * A client that asks for no resource scope gets {@value Scopes#SCHEDULE_READ}.
 */
@Component
public class AccessTokenScopeCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

    @Override
    public void customize(JwtEncodingContext context) {
        if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType()) || context.getPrincipal() == null) {
            return;
        }

        Set<String> requested = context.getAuthorizedScopes().stream()
                .filter(Scopes.RESOURCE::contains)
                .collect(Collectors.toSet());
        if (requested.isEmpty()) {
            requested = Set.of(Scopes.SCHEDULE_READ);
        }

        Set<String> allowed = Role.scopesOf(context.getPrincipal());
        Set<String> granted = requested.stream()
                .filter(allowed::contains)
                .collect(Collectors.toSet());

        context.getClaims().claim("scope", granted);
    }
}
