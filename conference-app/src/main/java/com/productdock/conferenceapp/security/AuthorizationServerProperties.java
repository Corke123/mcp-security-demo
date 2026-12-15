package com.productdock.conferenceapp.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "spring.security.oauth2.resourceserver.jwt")
public record AuthorizationServerProperties(String issuerUri) {
}
