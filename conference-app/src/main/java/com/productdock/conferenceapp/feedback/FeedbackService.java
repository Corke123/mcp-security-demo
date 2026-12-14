package com.productdock.conferenceapp.feedback;

import com.productdock.conferenceapp.feedback.internal.Comment;
import com.productdock.conferenceapp.feedback.internal.CommentRepository;
import com.productdock.conferenceapp.feedback.internal.Rating;
import com.productdock.conferenceapp.feedback.internal.RatingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class FeedbackService {

    private final CommentRepository commentRepository;
    private final RatingRepository ratingRepository;

    public FeedbackService(CommentRepository commentRepository, RatingRepository ratingRepository) {
        this.commentRepository = commentRepository;
        this.ratingRepository = ratingRepository;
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
