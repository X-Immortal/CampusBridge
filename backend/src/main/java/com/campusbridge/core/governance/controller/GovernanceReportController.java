package com.campusbridge.core.governance.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.governance.dto.CreateReport;
import com.campusbridge.core.governance.dto.MyReport;
import com.campusbridge.core.governance.entity.ModerationDecision;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.service.ReportDecisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class GovernanceReportController {
    private final ReportDecisionService reports;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MyReport> submit(@AuthenticationPrincipal UserPrincipal viewer,
                                        @Valid @RequestBody CreateReport request) {
        return ApiResponse.success(reports.submit(viewer.getUserId(), request));
    }

    @GetMapping
    public ApiResponse<PagedResult<MyReport>> mine(@AuthenticationPrincipal UserPrincipal viewer,
            @RequestParam(required = false) ReportState status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(reports.mine(viewer.getUserId(), status, page, size));
    }

    @GetMapping("/{id}/decision")
    public ApiResponse<ModerationDecision> result(@AuthenticationPrincipal UserPrincipal viewer,
                                                  @PathVariable long id) {
        return ApiResponse.success(reports.visibleDecision(id, viewer.getUserId()));
    }
}
