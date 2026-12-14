package com.productdock.conferenceapp.feedback;

import java.util.UUID;

public record RatingSummary(UUID talkId, double averageScore, long totalRatings) {

}
