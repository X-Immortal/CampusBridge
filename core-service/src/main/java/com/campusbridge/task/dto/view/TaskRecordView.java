package com.campusbridge.task.dto.view;

import com.campusbridge.payment.enums.EscrowStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record TaskRecordView(List<TaskHistoryView> history, List<CompletionSubmissionView> submissions,
                             List<NegotiationView> negotiations, @Nullable TaskDisputeView dispute,
                             @Nullable LocalDateTime cancellationAt, @Nullable LocalDateTime autoConfirmAt,
                             @Schema(enumAsRef = true) @Nullable EscrowStatus escrowStatus) {
}
