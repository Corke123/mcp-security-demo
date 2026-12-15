package com.productdock.conferenceapp.feedback;

import com.productdock.conferenceapp.feedback.internal.Comment;
import com.productdock.conferenceapp.feedback.internal.CommentRepository;
import com.productdock.conferenceapp.feedback.internal.Rating;
import com.productdock.conferenceapp.feedback.internal.RatingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class FeedbackService {

    private final CommentRepository commentRepository;
    private final RatingRepository ratingRepository;

    public FeedbackService(CommentRepository commentRepository, RatingRepository ratingRepository) {
        this.commentRepository = commentRepository;
        this.ratingRepository = ratingRepository;
    }

    public CommentView postComment(UUID talkId, String attendeeId, String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("Comment text must not be empty");
        }

        Comment saved = commentRepository.save(new Comment(null, talkId, attendeeId, text.trim(), Instant.now()));
        return toView(saved);
    }

    public void deleteOwnComment(UUID commentId, String attendeeId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("Comment not found: %s".formatted(commentId)));

        comment.assertOwnedBy(attendeeId);
        commentRepository.delete(comment);
    }

    public void deleteAnyComment(UUID commentId) {
        if (!commentRepository.existsById(commentId)) {
            throw new IllegalArgumentException("Comment not found: %s".formatted(commentId));
        }

        commentRepository.deleteById(commentId);
    }

    public void rateTalk(UUID talkId, String attendeeId, int score) {
        Rating rating = ratingRepository.findByTalkIdAndAttendeeId(talkId, attendeeId)
                .map(existing -> existing.withScore(score))
                .orElseGet(() -> new Rating(null, talkId, attendeeId, score));
        ratingRepository.save(rating);
    }

    @Transactional(readOnly = true)
    public List<CommentView> getCommentsForTalk(UUID talkId) {
        return commentRepository.findByTalkIdOrderByCreatedAtDesc(talkId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public RatingSummary getRatingSummary(UUID talkId) {
        List<Rating> ratings = ratingRepository.findByTalkId(talkId);
        double avg = ratings.stream()
                .mapToInt(Rating::score)
                .average()
                .orElse(0.0);

        return new RatingSummary(talkId, Math.round(avg * 10.0) / 10.0, ratings.size());
    }

    @Transactional(readOnly = true)
    public Map<UUID, Integer> getRatingsByAttendee(String attendeeId) {
        return ratingRepository.findByAttendeeId(attendeeId).stream()
                .collect(Collectors.toMap(Rating::talkId, Rating::score));
    }

    private CommentView toView(Comment comment) {
        return new CommentView(
                comment.id(),
                comment.talkId(),
                comment.authorId(),
                comment.text(),
                comment.createdAt()
        );
    }
}
