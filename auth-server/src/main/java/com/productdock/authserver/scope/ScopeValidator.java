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

import java.util.Set;
import java.util.function.Consumer;

import static java.util.function.Predicate.not;

/**
 * Rejects an authorization request, before the consent screen, when it asks for no scope at all,
 * or for a scope that the client or the logged-in user is not allowed to have.
 * <p>
 * The MCP library skips the consent screen when no scope is requested. Without this check, any
 * client could get a token for a logged-in user who approved nothing.
 */
public class ScopeValidator implements Consumer<OAuth2AuthorizationCodeRequestAuthenticationContext> {

    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    @Override
    public void accept(OAuth2AuthorizationCodeRequestAuthenticationContext context) {
        OAuth2AuthorizationCodeRequestAuthenticationToken request = context.getAuthentication();

        if (request.getScopes().isEmpty()) {
            throw invalidScope(request, "At least one scope is required");
        }
        requireAllowed(request, clientScopes(context.getRegisteredClient()), "Client");

        // The validator also runs before login; check the user only once we know who it is.
        if (request.getPrincipal() instanceof Authentication user && TRUST_RESOLVER.isAuthenticated(user)) {
            requireAllowed(request, Role.scopesOf(user), "User '%s'".formatted(user.getName()));
        }
    }

    /** Pre-registered clients declare their scopes; CIMD clients declare none and may ask for any. */
    private static Set<String> clientScopes(RegisteredClient client) {
        return client.getScopes().isEmpty() ? Scopes.RESOURCE : client.getScopes();
    }

    private static void requireAllowed(OAuth2AuthorizationCodeRequestAuthenticationToken request,
                                       Set<String> allowed, String who) {
        request.getScopes().stream()
                .filter(not(allowed::contains))
                .findFirst()
                .ifPresent(scope -> {
                    throw invalidScope(request, "%s is not allowed to request scope '%s'".formatted(who, scope));
                });
    }

    private static OAuth2AuthorizationCodeRequestAuthenticationException invalidScope(
            OAuth2AuthorizationCodeRequestAuthenticationToken request, String description) {
        var error = new OAuth2Error(OAuth2ErrorCodes.INVALID_SCOPE, description, null);
        return new OAuth2AuthorizationCodeRequestAuthenticationException(error, request);
    }
}
