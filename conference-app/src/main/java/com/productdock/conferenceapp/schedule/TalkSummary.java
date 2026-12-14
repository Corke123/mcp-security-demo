package com.productdock.conferenceapp.schedule;

import java.util.UUID;

public record TalkSummary(UUID id, String title, String speaker, String timeSlot, String room, String description) {
}
