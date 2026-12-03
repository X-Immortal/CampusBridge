package com.campusbridge.core.service;

import com.campusbridge.core.enums.ReportStatus;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.dto.request.CreateReportRequest;
import com.campusbridge.core.dto.request.ResolveReportRequest;
import com.campusbridge.core.entity.ModerationRecord;
import com.campusbridge.core.entity.Report;

public interface ReportService {
    Report createReport(Long reporterId, CreateReportRequest request);

    PagedResult<Report> listReports(
            Long reporterId,
            ReportStatus status,
            Integer page,
            Integer size);

    PagedResult<Report> listReportsForAdmin(
            ReportStatus status,
            Integer page,
            Integer size);

    ModerationRecord resolveReport(
            Long handlerId,
            Long reportId,
            ResolveReportRequest request);
}
