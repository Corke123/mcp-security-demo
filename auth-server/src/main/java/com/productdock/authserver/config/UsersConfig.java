package com.productdock.authserver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import static com.productdock.authserver.scope.Role.ATTENDEE;
import static com.productdock.authserver.scope.Role.ORGANIZER;

@Configuration
public class UsersConfig {

    @Bean
    UserDetailsService userDetailsService() {
        return new InMemoryUserDetailsManager(
                User.withUsername("marko").password("{noop}marko").roles(ATTENDEE.name()).build(),
                User.withUsername("ana").password("{noop}ana").roles(ATTENDEE.name()).build(),
                User.withUsername("admin").password("{noop}admin").roles(ATTENDEE.name(), ORGANIZER.name()).build()
        );
    }
}
