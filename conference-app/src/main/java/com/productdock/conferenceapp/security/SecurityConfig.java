package com.productdock.conferenceapp.security;

import org.springaicommunity.mcp.security.server.config.McpServerOAuth2Configurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthorizationServerProperties authorizationServerProperties, McpToolScopeStepUpFilter mcpToolScopeStepUpFilter) {
        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/talks/**", "/css/**", "/error").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterAfter(mcpToolScopeStepUpFilter, BearerTokenAuthenticationFilter.class)
                .with(McpServerOAuth2Configurer.mcpServerOAuth2(), mcp -> {
                    mcp.authorizationServer(authorizationServerProperties.issuerUri());
                    mcp.validateAudienceClaim(true);
                })
                .oauth2ResourceServer(oAuth2 -> oAuth2
                        .protectedResourceMetadata(prm -> prm
                                .protectedResourceMetadataCustomizer(metadata -> metadata
                                        .resource("http://localhost:8080/mcp")
                                        .authorizationServer(authorizationServerProperties.issuerUri())
                                        .resourceName("Conference MCP Server")
                                        .scopes(scopes -> {
                                            scopes.clear();
                                            scopes.add("schedule:read");
                                        }))))
                .csrf(CsrfConfigurer::disable)
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
        config.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

}
