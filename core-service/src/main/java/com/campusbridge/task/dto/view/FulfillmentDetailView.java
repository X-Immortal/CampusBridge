package com.campusbridge.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record FulfillmentDetailView(
        TaskFulfillmentView fulfillment,
        PublicTaskSummary task,
        @Schema(types = {"string", "null"}, description = "按本次履约参与关系和状态展示") String routeHint,
        List<CompletionSubmissionView> submissions,
        List<FulfillmentHistoryView> history,
        List<NegotiationView> negotiations,
        @Schema(description = "无关联争议时为空") TaskDisputeView dispute) {
}
