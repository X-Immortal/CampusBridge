package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "同一举报目标下待处理工单的聚合")
public record ReportGroup(
        ReportTarget targetType,
        long targetId,
        @Schema(description = "最近一次举报记录的目标摘要") String targetSummary,
        long reportCount,
        long latestReportId,
        LocalDateTime lastReportedAt) {

    /** 聚合查询的原始行，摘要由服务层按最近一条举报回填。 */
    public record Row(ReportTarget targetType, long targetId, long reportCount, long latestReportId,
                      LocalDateTime lastReportedAt) {
        public ReportGroup toView(ContentReport latest) {
            String summary = latest == null ? null : ReportTargetSummary.of(latest);
            return new ReportGroup(targetType, targetId, summary, reportCount, latestReportId, lastReportedAt);
        }
    }
}
