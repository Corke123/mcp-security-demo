package com.productdock.conferenceapp.schedule.internal;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.util.UUID;

@Table("talks")
public record Talk(@Id UUID id, String title, String speaker, String timeSlot, String room, String description) {
}
