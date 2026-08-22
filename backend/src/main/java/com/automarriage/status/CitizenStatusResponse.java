package com.automarriage.status;

import java.util.List;

public record CitizenStatusResponse(
    String applicationNumber,
    String status,
    String nextAction,
    List<CitizenTimelineItem> timeline) {}
