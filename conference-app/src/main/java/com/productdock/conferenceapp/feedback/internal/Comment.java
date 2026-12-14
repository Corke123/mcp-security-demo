package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("comments")
public record Comment(@Id UUID id, UUID talkId, String authorId, String text, Instant createdAt) {
}
