package com.campusbridge.discovery.dto.view;

import com.campusbridge.credit.enums.CreditSourceType;
import java.time.LocalDateTime;

public record CreditHistoryView(long id, String reason, int changeValue, int scoreAfter, CreditSourceType sourceType,
                                long sourceId, Long fulfillmentId, LocalDateTime createdAt) {
}
