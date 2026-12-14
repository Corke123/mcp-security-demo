package com.productdock.conferenceapp.feedback;

import java.time.Instant;
import java.util.UUID;

public record CommentView(UUID id, UUID talkId, String author, String text, Instant createdAt) {
}
