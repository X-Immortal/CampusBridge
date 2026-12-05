package com.campusbridge.core.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.dto.ReportGroup;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.enums.ReportState;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ContentReportMapper extends BaseMapper<ContentReport> {
    @Select("""
            SELECT id FROM reports WHERE target_type=#{type} AND target_id=#{targetId} AND status='PENDING'
             ORDER BY id FOR UPDATE
            """)
    List<Long> lockPending(ReportTarget type, long targetId);

    @Select("""
            <script>
            SELECT target_type,target_id,COUNT(*) AS report_count,MAX(id) AS latest_report_id,
                   MAX(created_at) AS last_reported_at FROM reports
            <where>
              <if test="state != null">status=#{state}</if>
              <if test="type != null">AND target_type=#{type}</if>
            </where>
             GROUP BY target_type,target_id ORDER BY last_reported_at DESC,latest_report_id DESC
            </script>
            """)
    Page<ReportGroup> groups(Page<ReportGroup> page, ReportState state, ReportTarget type);
}
