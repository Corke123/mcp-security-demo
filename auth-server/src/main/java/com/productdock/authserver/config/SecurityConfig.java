package com.productdock.authserver.config;

import com.productdock.authserver.scope.ScopeValidator;
import org.springaicommunity.mcp.security.authorizationserver.config.LocalhostWildcardPortValidator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import static org.springaicommunity.mcp.security.authorizationserver.config.McpAuthorizationServerConfigurer.mcpAuthorizationServer;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http) {
        // Claude Code redirects to http://localhost:<random port>, so allow any localhost port
        var requestValidator = new LocalhostWildcardPortValidator().andThen(new ScopeValidator());

        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .with(mcpAuthorizationServer(), mcp -> mcp
                        .dynamicClientRegistration(false)
                        .cimd(true)
                        // The validator is needed twice: the MCP configurer sets it on the authorization
                        // provider, the endpoint setting also applies it to the pre-validation filter
                        .authorizationCodeRequestValidator(requestValidator)
                        .authorizationServer(authServer -> authServer
                                .oidc(Customizer.withDefaults())
                                // Configures both the pre-validation filter and the auth provider (Spring Security 7.2+)
                                .authorizationEndpoint(endpoint -> endpoint
                                        .authorizationCodeRequestAuthenticationValidator(requestValidator))))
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
}
