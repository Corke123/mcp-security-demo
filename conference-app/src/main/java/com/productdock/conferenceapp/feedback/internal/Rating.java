package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.util.UUID;

@Table("ratings")
public record Rating(@Id UUID id, UUID talkId, String attendeeId, int score) {

    public Rating {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Rating score must be between 1 and 5");
        }
    }

    public static Rating create(UUID talkId, String attendeeId, int score) {
        return new Rating(UUID.randomUUID(), talkId, attendeeId, score);
    }

    public Rating withScore(int newScore) {
        return new Rating(id, talkId, attendeeId, newScore);
    }
}
