package com.productdock.conferenceapp.schedule;

import com.productdock.conferenceapp.schedule.internal.Talk;
import com.productdock.conferenceapp.schedule.internal.TalkRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ScheduleService {

    private final TalkRepository talkRepository;

    public ScheduleService(TalkRepository talkRepository) {
        this.talkRepository = talkRepository;
    }

    public List<TalkSummary> listTalks() {
        return talkRepository.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    private TalkSummary toSummary(Talk talk) {
        return new TalkSummary(
                talk.id(),
                talk.title(),
                talk.speaker(),
                talk.timeSlot(),
                talk.room(),
                talk.description()
        );
    }
}
