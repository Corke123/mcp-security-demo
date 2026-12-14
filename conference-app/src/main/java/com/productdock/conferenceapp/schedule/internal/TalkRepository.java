package com.productdock.conferenceapp.schedule.internal;

import org.springframework.data.repository.ListCrudRepository;

import java.util.UUID;

public interface TalkRepository extends ListCrudRepository<Talk, UUID> {
}
