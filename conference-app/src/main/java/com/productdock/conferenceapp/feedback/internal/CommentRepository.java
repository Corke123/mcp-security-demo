package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.repository.ListCrudRepository;

import java.util.List;
import java.util.UUID;

public interface CommentRepository extends ListCrudRepository<Comment, UUID> {
    List<Comment> findByTalkIdOrderByCreatedAtDesc(UUID talkId);
}
