package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record MyReport(long id, ReportTarget targetType, long targetId, String targetSummary,
                       String reason, String description,
                       ReportState status, Long moderationDecisionId, LocalDateTime createdAt,
                       LocalDateTime handledAt) {
    private static final int SUMMARY_LENGTH = 80;

    public static MyReport from(ContentReport row) {
        return new MyReport(row.getId(), row.getTargetType(), row.getTargetId(), summarize(row),
                row.getReason(), row.getDescription(),
                row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(), row.getHandledAt());
    }

    private static String summarize(ContentReport row) {
        Map<String, Object> snapshot = row.getEvidenceSnapshot();
        if (snapshot == null) {
            return null;
        }
        Object value = switch (row.getTargetType()) {
            case POST, TASK -> snapshot.get("title");
            case REPLY -> snapshot.get("content");
            case USER -> snapshot.get("nickname");
            case MESSAGE -> messageText(snapshot, row.getTargetId());
        };
        if (!(value instanceof String text) || text.isBlank()) {
            return row.getTargetType() == ReportTarget.MESSAGE ? "图片消息" : null;
        }
        String summary = text.replaceAll("[\\h\\v]+", " ").strip();
        int length = summary.codePointCount(0, summary.length());
        return length > SUMMARY_LENGTH
                ? summary.substring(0, summary.offsetByCodePoints(0, SUMMARY_LENGTH - 1)) + "…" : summary;
    }

    private static Object messageText(Map<String, Object> snapshot, long targetId) {
        if (snapshot.containsKey("targetContent")) {
            return snapshot.get("targetContent");
        }
        if (snapshot.get("messages") instanceof List<?> messages) {
            for (Object entry : messages) {
                if (entry instanceof Map<?, ?> message
                        && message.get("id") instanceof Number id && id.longValue() == targetId) {
                    return message.get("content");
                }
            }
        }
        return null;
    }
}
