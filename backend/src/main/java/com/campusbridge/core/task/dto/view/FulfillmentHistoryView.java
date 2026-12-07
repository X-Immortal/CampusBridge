package com.campusbridge.core.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.entity.FulfillmentHistory;
import com.campusbridge.core.task.enums.FulfillmentEventType;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

@Schema(description = "单次履约的状态流转记录")
public record FulfillmentHistoryView(Long id, Long fulfillmentId,
        @Schema(description = "首次接单时为空") FulfillmentStatus fromStatus,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FulfillmentStatus toStatus,
        Long operatorId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FulfillmentEventType eventType,
        @Schema(types = {"string", "null"}, maxLength = 500) String note, LocalDateTime createdAt) {
    public static FulfillmentHistoryView from(FulfillmentHistory row) {
        return new FulfillmentHistoryView(row.getId(), row.getFulfillmentId(), row.getFromStatus(),
                row.getToStatus(), row.getOperatorId(), row.getEventType(), row.getNote(), row.getCreatedAt());
    }
}
