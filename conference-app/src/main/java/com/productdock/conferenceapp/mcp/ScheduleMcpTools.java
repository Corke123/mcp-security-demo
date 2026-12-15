package com.productdock.conferenceapp.mcp;

import com.productdock.conferenceapp.schedule.ScheduleService;
import com.productdock.conferenceapp.schedule.TalkSummary;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class ScheduleMcpTools {

    private final ScheduleService scheduleService;

    public ScheduleMcpTools(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @PreAuthorize("hasAuthority('SCOPE_schedule:read')")
    @McpTool(name = "list_talks", description = "List all conference talks with IDs, speakers, and time slots")
    public List<TalkSummary> listTalks() {
        return scheduleService.listTalks();
    }

    @PreAuthorize("hasAuthority('SCOPE_schedule:read')")
    @McpTool(name = "get_talk_details", description = "Get details for a specific talk by its ID")
    public TalkSummary getTalkDetails(@McpToolParam(description = "Talk ID, in form of UUID") UUID talkId) {
        return scheduleService.findTalk(talkId)
                .orElseThrow(() -> new IllegalArgumentException("Talk not found: " + talkId));
    }
}
