package com.campusbridge.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.dto.view.ReportGroup;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ContentReportMapper extends BaseMapper<ContentReport> {
    @Select("""
            SELECT COUNT(*) OVER () AS report_count, id AS latest_report_id
            FROM reports WHERE target_type=#{type} AND target_id=#{targetId} AND status='PENDING'
            ORDER BY created_at DESC, id DESC LIMIT 1
            """)
    ReportScope pendingScope(ReportTarget type, UUID targetId);

    @Select("""
            SELECT id FROM reports WHERE target_type=#{type} AND target_id=#{targetId} AND status='PENDING'
             ORDER BY created_at, id FOR UPDATE
            """)
    List<UUID> lockPending(ReportTarget type, UUID targetId);

    default int settlePending(List<UUID> reportIds, ReportState result, UUID decisionId, LocalDateTime handledAt) {
        return update(Wrappers.<ContentReport>lambdaUpdate()
                .in(ContentReport::getId, reportIds)
                .eq(ContentReport::getStatus, ReportState.PENDING)
                .set(ContentReport::getStatus, result)
                .set(ContentReport::getModerationDecisionId, decisionId)
                .set(ContentReport::getHandledAt, handledAt));
    }

    default Page<ContentReport> pageReports(Page<ContentReport> page, UUID reporterId, ReportState status,
                                            ReportTarget type, UUID targetId) {
        return selectPage(page, Wrappers.<ContentReport>lambdaQuery()
                .eq(reporterId != null, ContentReport::getReporterId, reporterId)
                .eq(status != null, ContentReport::getStatus, status)
                .eq(type != null, ContentReport::getTargetType, type)
                .eq(targetId != null, ContentReport::getTargetId, targetId)
                .orderByDesc(ContentReport::getCreatedAt, ContentReport::getId));
    }

    Page<ReportGroup.Row> groups(Page<ReportGroup.Row> page, @Param("state") ReportState state,
                            @Param("type") ReportTarget type);
}
