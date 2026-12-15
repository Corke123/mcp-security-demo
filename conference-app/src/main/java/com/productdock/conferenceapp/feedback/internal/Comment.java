package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("comments")
public record Comment(@Id UUID id, UUID talkId, String authorId, String text, Instant createdAt) {

    public static Comment create(UUID talkId, String authorId, String text) {
        return new Comment(UUID.randomUUID(), talkId, authorId, text, Instant.now());
    }

    public void assertOwnedBy(String attendeeId) {
        if (!this.authorId.equals(attendeeId)) {
            throw new SecurityException("Ownership violation: attendee '%s' cannot delete comment owned by '%s'"
                    .formatted(attendeeId, this.authorId));
        }
    }
}
