package com.productdock.authserver.scope;

import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationContext;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationException;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

import static java.util.function.Predicate.not;

/**
 * Rejects an authorization request, before the consent screen, when it asks for a scope
 * that the client or the logged-in user is not allowed to have.
 */
public class ScopeValidator implements Consumer<OAuth2AuthorizationCodeRequestAuthenticationContext> {

    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    @Override
    public void accept(OAuth2AuthorizationCodeRequestAuthenticationContext context) {
        OAuth2AuthorizationCodeRequestAuthenticationToken request = context.getAuthentication();

        requireAllowed(request, clientScopes(context.getRegisteredClient()), "Client");

        // The validator also runs before login; check the user only once we know who it is.
        if (request.getPrincipal() instanceof Authentication user && TRUST_RESOLVER.isAuthenticated(user)) {
            requireAllowed(request, userScopes(user), "User '%s'".formatted(user.getName()));
        }
    }

    /** Pre-registered clients declare their scopes; CIMD clients declare none and may ask for any. */
    private static Set<String> clientScopes(RegisteredClient client) {
        return client.getScopes().isEmpty() ? allScopes() : client.getScopes();
    }

    private static Set<String> userScopes(Authentication user) {
        Set<String> scopes = new HashSet<>(Scopes.OIDC);
        scopes.addAll(Role.scopesOf(user));
        return scopes;
    }

    private static Set<String> allScopes() {
        Set<String> scopes = new HashSet<>(Scopes.OIDC);
        scopes.addAll(Scopes.RESOURCE);
        return scopes;
    }

    private static void requireAllowed(OAuth2AuthorizationCodeRequestAuthenticationToken request,
                                       Set<String> allowed, String who) {
        request.getScopes().stream()
                .filter(not(allowed::contains))
                .findFirst()
                .ifPresent(scope -> {
                    var error = new OAuth2Error(OAuth2ErrorCodes.INVALID_SCOPE,
                            "%s is not allowed to request scope '%s'".formatted(who, scope), null);
                    throw new OAuth2AuthorizationCodeRequestAuthenticationException(error, request);
                });
    }
}
