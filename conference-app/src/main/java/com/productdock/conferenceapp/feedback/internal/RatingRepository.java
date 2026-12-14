package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.repository.ListCrudRepository;

import java.util.List;
import java.util.UUID;

public interface RatingRepository extends ListCrudRepository<Rating, UUID> {
    List<Rating> findByTalkId(UUID talkId);
}
