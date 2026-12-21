package com.productdock.authserver.config;

import org.springaicommunity.mcp.security.authorizationserver.config.LocalhostWildcardPortValidator;
import org.springaicommunity.mcp.security.authorizationserver.config.McpAuthorizationServerConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationContext;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationException;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    private static final Set<String> SERVER_SUPPORTED_SCOPES;

    static {
        Set<String> scopes = new LinkedHashSet<>(UsersConfig.OIDC_SCOPES);
        scopes.addAll(UsersConfig.ALL_RESOURCE_SCOPES);
        SERVER_SUPPORTED_SCOPES = Set.copyOf(scopes);
    }

    @Bean
    SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http) {
        var requestValidator = new LocalhostWildcardPortValidator().andThen(mcpScopeValidator());

        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .with(McpAuthorizationServerConfigurer.mcpAuthorizationServer(), mcpAuthServer -> mcpAuthServer
                        .authorizationServer(authServer -> authServer
                                .oidc(Customizer.withDefaults())
                                // Configures both the pre-validation filter and the auth provider (Spring Security 7.2+)
                                .authorizationEndpoint(oAuth2AuthorizationEndpointConfigurer -> oAuth2AuthorizationEndpointConfigurer
                                        .authorizationCodeRequestAuthenticationValidator(requestValidator))
                        )
                        // Claude Code uses `localhost` for the domain of its redirect_uris
                        .authorizationCodeRequestValidator(requestValidator)
                        .dynamicClientRegistration(false)
                        .cimd(true))
                .formLogin(Customizer.withDefaults())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .build();

    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
        config.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return source;
    }

    private Consumer<OAuth2AuthorizationCodeRequestAuthenticationContext> mcpScopeValidator() {
        return context -> {
            OAuth2AuthorizationCodeRequestAuthenticationToken authRequest = context.getAuthentication();
            RegisteredClient registeredClient = context.getRegisteredClient();

            // 1. Client-level check: use static client scopes if defined, otherwise allow server catalog for CIMD clients
            Set<String> clientAllowedScopes = registeredClient.getScopes().isEmpty()
                    ? SERVER_SUPPORTED_SCOPES
                    : registeredClient.getScopes();

            for (String requestedScope : authRequest.getScopes()) {
                if (!clientAllowedScopes.contains(requestedScope)) {
                    throwInvalidScope(
                            "Client is not allowed to request scope: " + requestedScope,
                            authRequest,
                            registeredClient
                    );
                }
            }

            // 2. User-role check: once the principal is actually logged in (not anonymous), reject disallowed scopes prior to consent
            if (authRequest.getPrincipal() instanceof Authentication principal
                    && TRUST_RESOLVER.isAuthenticated(principal)) {

                Set<String> userAllowedScopes = new LinkedHashSet<>(UsersConfig.OIDC_SCOPES);
                userAllowedScopes.addAll(UsersConfig.resourceScopesFor(principal));

                for (String requestedScope : authRequest.getScopes()) {
                    if (!userAllowedScopes.contains(requestedScope)) {
                        throwInvalidScope(
                                "User '%s' is not authorized for scope '%s'"
                                        .formatted(principal.getName(), requestedScope),
                                authRequest,
                                registeredClient
                        );
                    }
                }
            }
        };
    }

    private static void throwInvalidScope(
            String description,
            OAuth2AuthorizationCodeRequestAuthenticationToken authRequest,
            RegisteredClient registeredClient) {

        OAuth2Error error = new OAuth2Error(
                OAuth2ErrorCodes.INVALID_SCOPE,
                description,
                "https://datatracker.ietf.org/doc/html/rfc6749#section-4.1.2.1"
        );

        String redirectUri = StringUtils.hasText(authRequest.getRedirectUri())
                ? authRequest.getRedirectUri()
                : registeredClient.getRedirectUris().iterator().next();

        OAuth2AuthorizationCodeRequestAuthenticationToken tokenForRedirect =
                new OAuth2AuthorizationCodeRequestAuthenticationToken(
                        authRequest.getAuthorizationUri(),
                        authRequest.getClientId(),
                        (Authentication) authRequest.getPrincipal(),
                        redirectUri,
                        authRequest.getState(),
                        authRequest.getScopes(),
                        authRequest.getAdditionalParameters()
                );

        throw new OAuth2AuthorizationCodeRequestAuthenticationException(error, tokenForRedirect);
    }
}
