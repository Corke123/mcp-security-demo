package com.productdock.conferenceapp.mcp;

import com.productdock.conferenceapp.feedback.CommentView;
import com.productdock.conferenceapp.feedback.FeedbackService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
public class FeedbackMcpTools {

    private final FeedbackService feedbackService;

    public FeedbackMcpTools(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @McpTool(name = "post_comment", description = "Post a public comment on a conference talk as the given attendee")
    public CommentView postComment(
            @McpToolParam(description = "Attendee ID") String attendeeId,
            @McpToolParam(description = "Talk ID, in form of UUID") UUID talkId,
            @McpToolParam(description = "Comment text") String text) {
        return feedbackService.postComment(talkId, attendeeId, text);
    }

    @McpTool(name = "rate_talk", description = "Rate a conference talk from 1 to 5 (updates your previous rating if already rated)")
    public String rateTalk(
            @McpToolParam(description = "Attendee ID") String attendeeId,
            @McpToolParam(description = "Talk ID, e.g. in form of UUID") UUID talkId,
            @McpToolParam(description = "Score between 1 and 5") int score) {
        feedbackService.rateTalk(talkId, attendeeId, score);
        return "Saved rating " + score + "/5 for " + talkId + " as " + attendeeId;
    }

    @McpTool(name = "get_my_ratings", description = "View your own private talk ratings")
    public Map<UUID, Integer> getMyRatings(
            @McpToolParam(description = "Attendee ID") String attendeeId) {
        return feedbackService.getRatingsByAttendee(attendeeId);
    }

    @McpTool(name = "delete_my_comment", description = "Delete one of your own comments by comment ID")
    public String deleteMyComment(
            @McpToolParam(description = "Attendee ID") String attendeeId,
            @McpToolParam(description = "UUID comment ID") UUID commentId) {
        feedbackService.deleteOwnComment(commentId, attendeeId);
        return "Deleted comment " + commentId;
    }

    @McpTool(name = "delete_any_comment", description = "Organizer-only: delete any attendee's comment by comment ID")
    public String deleteAnyComment(
            @McpToolParam(description = "UUID comment ID") UUID commentId) {
        feedbackService.deleteAnyComment(commentId);
        return "Moderator deleted comment " + commentId;
    }
}
