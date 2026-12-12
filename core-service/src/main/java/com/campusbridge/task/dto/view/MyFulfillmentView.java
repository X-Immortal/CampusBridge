package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentRole;
import java.time.LocalDateTime;

public record MyFulfillmentView(FulfillmentView fulfillment, PublicTaskSummary task, FulfillmentRole myRole,
                                String peerName, LocalDateTime submittedAt,
                                LocalDateTime confirmationTimeoutRemindedAt) {
    public static MyFulfillmentView from(TaskFulfillment row, PublicTaskSummary task, long viewer) {
        boolean requester = row.getRequesterId() == viewer;
        return new MyFulfillmentView(FulfillmentView.from(row), task,
                requester ? FulfillmentRole.REQUESTER : FulfillmentRole.PROVIDER,
                requester ? row.getProviderName() : row.getRequesterName(),
                row.getSubmittedAt(), row.getConfirmationTimeoutRemindedAt());
    }
}
