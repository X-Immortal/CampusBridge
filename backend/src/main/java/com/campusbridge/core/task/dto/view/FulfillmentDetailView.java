package com.campusbridge.core.task.dto.view;

import java.util.List;

public record FulfillmentDetailView(
        TaskFulfillmentView fulfillment,
        PublicTaskSummary task,
        String routeHint,
        List<CompletionSubmissionView> submissions,
        List<FulfillmentHistoryView> history,
        TaskDisputeView dispute) {
}
