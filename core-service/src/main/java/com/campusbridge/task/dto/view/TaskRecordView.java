package com.campusbridge.task.dto.view;

import com.campusbridge.payment.entity.PaymentOrder;
import java.time.LocalDateTime;
import java.util.List;

public record TaskRecordView(List<TaskHistoryView> history, List<CompletionSubmissionView> submissions,
                             List<NegotiationView> negotiations, TaskDisputeView dispute,
                             LocalDateTime cancellationAt, LocalDateTime autoConfirmAt,
                             PaymentOrder.State escrowStatus) {
}
