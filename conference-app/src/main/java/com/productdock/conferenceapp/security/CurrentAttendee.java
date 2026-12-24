package com.productdock.conferenceapp.security;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class CurrentAttendee {

    public String id() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return Objects.requireNonNull(authentication, "No authenticated attendee").getName();
    }
}
