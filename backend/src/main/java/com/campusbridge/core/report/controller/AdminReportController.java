package com.campusbridge.core.report.controller;

import com.campusbridge.core.report.enums.ReportStatus;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.report.dto.request.ResolveReportRequest;
import com.campusbridge.core.report.entity.ModerationRecord;
import com.campusbridge.core.report.entity.Report;
import com.campusbridge.core.report.service.ReportService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminReportController {
    private final ReportService reportService;

    @GetMapping("/reports")
    public ApiResponse<PagedResult<Report>> listReports(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        return ApiResponse.success(reportService.listReportsForAdmin(status, page, size));
    }

    @PostMapping("/reports/{reportId}/resolve")
    public ApiResponse<ModerationRecord> resolveReport(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long reportId,
            @Valid @RequestBody ResolveReportRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(reportService.resolveReport(currentUserId, reportId, request));
    }
}
