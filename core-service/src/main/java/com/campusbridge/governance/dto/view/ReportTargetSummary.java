package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** 从举报快照中提取目标摘要，私信只取被举报的那一条。 */
final class ReportTargetSummary {
    private static final int SUMMARY_LENGTH = 80;

    private ReportTargetSummary() {
    }

    static @Nullable String of(ContentReport row) {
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

    private static @Nullable Object messageText(Map<String, Object> snapshot, UUID targetId) {
        if (snapshot.containsKey("targetContent")) {
            return snapshot.get("targetContent");
        }
        if (snapshot.get("messages") instanceof List<?> messages) {
            for (Object entry : messages) {
                if (entry instanceof Map<?, ?> message
                        && targetId.toString().equals(message.get("id"))) {
                    return message.get("content");
                }
            }
        }
        return null;
    }
}
