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
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ContentReportMapper extends BaseMapper<ContentReport> {
    @Select("""
            SELECT COUNT(*) AS report_count, MAX(id) AS latest_report_id
            FROM reports WHERE target_type=#{type} AND target_id=#{targetId} AND status='PENDING'
            """)
    ReportScope pendingScope(ReportTarget type, long targetId);

    @Select("""
            SELECT id FROM reports WHERE target_type=#{type} AND target_id=#{targetId} AND status='PENDING'
             ORDER BY id FOR UPDATE
            """)
    List<Long> lockPending(ReportTarget type, long targetId);

    default int settlePending(List<Long> reportIds, ReportState result, long decisionId, LocalDateTime handledAt) {
        return update(Wrappers.<ContentReport>lambdaUpdate()
                .in(ContentReport::getId, reportIds)
                .eq(ContentReport::getStatus, ReportState.PENDING)
                .set(ContentReport::getStatus, result)
                .set(ContentReport::getModerationDecisionId, decisionId)
                .set(ContentReport::getHandledAt, handledAt));
    }

    default Page<ContentReport> pageReports(Page<ContentReport> page, Long reporterId, ReportState status,
                                            ReportTarget type, Long targetId) {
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
