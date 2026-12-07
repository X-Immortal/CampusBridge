package com.campusbridge.core.task.dto.view;

import java.util.List;

public record FulfillmentRecordView(List<FulfillmentHistoryView> history, List<CompletionSubmissionView> submissions) {
}
