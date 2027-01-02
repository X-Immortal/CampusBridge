package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "同一举报目标下待处理工单的聚合")
public record ReportGroup(
        ReportTarget targetType,
        UUID targetId,
        @Schema(description = "最近一次举报记录的目标摘要") @Nullable String targetSummary,
        long reportCount,
        UUID latestReportId,
        LocalDateTime lastReportedAt) {

    /** 聚合查询的原始行，摘要由服务层按最近一条举报回填。 */
    public record Row(ReportTarget targetType, UUID targetId, long reportCount, UUID latestReportId,
                      LocalDateTime lastReportedAt) {
        public ReportGroup toView(@Nullable ContentReport latest) {
            String summary = latest == null ? null : ReportTargetSummary.of(latest);
            return new ReportGroup(targetType, targetId, summary, reportCount, latestReportId, lastReportedAt);
        }
    }
}
