package com.campusbridge.task.dto.view;

import java.util.List;

public record FulfillmentRecordView(List<FulfillmentHistoryView> history, List<CompletionSubmissionView> submissions) {
}
