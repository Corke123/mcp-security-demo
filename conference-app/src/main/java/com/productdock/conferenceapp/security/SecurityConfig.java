package com.productdock.conferenceapp.security;

import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Objects;

import static org.springaicommunity.mcp.security.server.config.McpServerOAuth2Configurer.mcpServerOAuth2;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, OAuth2ResourceServerProperties resourceServer,
                                            JwtDecoder jwtDecoder) {
        var jwt = resourceServer.getJwt();
        String issuer = Objects.requireNonNull(jwt.getIssuerUri(), "issuer-uri must be set");

        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/talks/**", "/css/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .with(mcpServerOAuth2(), mcp -> mcp
                        .authorizationServer(issuer)
                        // Spring Boot's decoder checks the issuer and the audience from application.yaml
                        .jwtDecoder(jwtDecoder)
                        .protectedResourceMetadataCustomizer(metadata -> metadata
                                .resource(jwt.getAudiences().getFirst())
                                .authorizationServer(issuer)
                                // Clients ask for this scope at login; the others come through step-up
                                .scope(StepUpAuthorizationFilter.BASELINE_SCOPE)))
                .addFilterAfter(new StepUpAuthorizationFilter(), BearerTokenAuthenticationFilter.class)
                .csrf(AbstractHttpConfigurer::disable)
                .build();
    }
}
