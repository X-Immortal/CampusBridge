package com.campusbridge.core.governance.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.governance.dto.query.ReportQuery;
import com.campusbridge.core.governance.dto.request.CreateReport;
import com.campusbridge.core.governance.dto.view.MyReport;
import com.campusbridge.core.governance.dto.view.ReportDecisionView;
import com.campusbridge.core.governance.service.ReportDecisionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户举报")
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class GovernanceReportController {
    private final ReportDecisionService reports;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "提交用户举报")
    public ApiResponse<MyReport> submit(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal viewer,
                                        @Valid @RequestBody CreateReport request) {
        return ApiResponse.success(reports.submit(viewer.getUserId(), request));
    }

    @GetMapping
    @Operation(summary = "分页查询本人举报")
    public ApiResponse<PagedResult<MyReport>> mine(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal viewer,
            @Valid @ModelAttribute ReportQuery query) {
        return ApiResponse.success(reports.mine(viewer.getUserId(), query.getStatus(),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/{id}/decision")
    @Operation(summary = "查询本人举报的结案结果")
    public ApiResponse<ReportDecisionView> result(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal viewer,
            @PathVariable @Positive long id) {
        return ApiResponse.success(ReportDecisionView.from(reports.visibleDecision(id, viewer.getUserId())));
    }
}
