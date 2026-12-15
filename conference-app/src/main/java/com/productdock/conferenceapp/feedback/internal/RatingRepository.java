package com.productdock.conferenceapp.feedback.internal;

import org.springframework.data.repository.ListCrudRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RatingRepository extends ListCrudRepository<Rating, UUID> {
    Optional<Rating> findByTalkIdAndAttendeeId(UUID talkId, String attendeeId);
    List<Rating> findByTalkId(UUID talkId);
    List<Rating> findByAttendeeId(String attendeeId);
}
