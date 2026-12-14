package com.productdock.conferenceapp.web;

import com.productdock.conferenceapp.feedback.CommentView;
import com.productdock.conferenceapp.feedback.FeedbackService;
import com.productdock.conferenceapp.feedback.RatingSummary;
import com.productdock.conferenceapp.schedule.ScheduleService;
import com.productdock.conferenceapp.schedule.TalkSummary;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
public class ConferenceWebController {

    private final ScheduleService scheduleService;
    private final FeedbackService feedbackService;

    public ConferenceWebController(ScheduleService scheduleService, FeedbackService feedbackService) {
        this.scheduleService = scheduleService;
        this.feedbackService = feedbackService;
    }

    @GetMapping({"/", "/talks"})
    public String talks(Model model) {
        List<TalkPageItem> items = scheduleService.listTalks().stream()
                .map(talk -> new TalkPageItem(
                        talk,
                        feedbackService.getRatingSummary(talk.id()),
                        feedbackService.getCommentsForTalk(talk.id())
                ))
                .toList();

        model.addAttribute("talks", items);
        return "talks";
    }

    public record TalkPageItem(TalkSummary talkSummary, RatingSummary rating, List<CommentView> comments) {
    }
}
