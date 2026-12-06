package com.campusbridge.core.governance.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.governance.dto.query.AdminReportQuery;
import com.campusbridge.core.governance.dto.query.ReportGroupQuery;
import com.campusbridge.core.governance.dto.query.ReviewTicketQuery;
import com.campusbridge.core.governance.dto.request.DismissReportRequest;
import com.campusbridge.core.governance.dto.request.PunishReportRequest;
import com.campusbridge.core.governance.dto.request.ReviewReason;
import com.campusbridge.core.governance.dto.view.ModerationDecisionView;
import com.campusbridge.core.governance.dto.view.ReportGroup;
import com.campusbridge.core.governance.dto.view.ReportView;
import com.campusbridge.core.governance.dto.view.ReviewTicketView;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容治理")
@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class GovernanceAdminController {
    private final ReportDecisionService reports;
    private final ReviewTicketService tickets;

    @GetMapping("/reports")
    @Operation(summary = "分页查询举报记录")
    public ApiResponse<PagedResult<ReportView>> reports(@Valid @ModelAttribute AdminReportQuery query) {
        return ApiResponse.success(reports.list(null, query.getStatus(), query.getTargetType(),
                query.getTargetId(), query.getPage(), query.getSize()).map(ReportView::from));
    }

    @GetMapping("/reports/targets")
    @Operation(summary = "按目标聚合查询举报")
    public ApiResponse<PagedResult<ReportGroup>> groups(@Valid @ModelAttribute ReportGroupQuery query) {
        return ApiResponse.success(reports.groups(
                query.getStatus(), query.getTargetType(), query.getPage(), query.getSize()));
    }

    @GetMapping("/reports/{id}")
    @Operation(summary = "读取举报及证据快照")
    public ApiResponse<ReportView> report(@PathVariable @Positive long id) {
        return ApiResponse.success(ReportView.from(reports.get(id)));
    }

    @GetMapping("/reports/{id}/images/{fileId}")
    @Operation(summary = "读取举报证据图片")
    public ResponseEntity<Resource> reportImage(@PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return reports.image(id, fileId).toResponse();
    }

    @PostMapping("/reports/{id}/dismiss")
    @Operation(summary = "驳回同一目标的待处理举报")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<ModerationDecisionView> dismiss(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody(required = false) DismissReportRequest request) {
        String note = request == null ? null : request.decisionNote();
        return ApiResponse.success(ModerationDecisionView.from(reports.dismiss(id, admin.getUserId(), note)));
    }

    @PostMapping("/reports/{id}/punish")
    @Operation(summary = "合并裁决同一目标的待处理举报")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<ModerationDecisionView> punish(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody PunishReportRequest request) {
        return ApiResponse.success(ModerationDecisionView.from(reports.punish(id, admin.getUserId(),
                request.severity(), request.decisionNote(), request.disableAccount())));
    }

    @GetMapping("/moderation-decisions/{id}")
    @Operation(summary = "读取管理员可见的裁决详情")
    public ApiResponse<ModerationDecisionView> decision(@PathVariable @Positive long id) {
        return ApiResponse.success(ModerationDecisionView.from(reports.decision(id)));
    }

    @GetMapping("/content-reviews")
    @Operation(summary = "分页查询内容审核工单")
    public ApiResponse<PagedResult<ReviewTicketView>> tickets(@Valid @ModelAttribute ReviewTicketQuery query) {
        return ApiResponse.success(tickets.list(query.getStatus(), query.getTargetType(),
                query.getPage(), query.getSize()).map(ReviewTicketView::from));
    }

    @GetMapping("/content-reviews/{id}")
    @Operation(summary = "读取内容审核工单")
    public ApiResponse<ReviewTicketView> ticket(@PathVariable @Positive long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.get(id)));
    }

    @GetMapping("/content-reviews/{id}/images/{fileId}")
    @Operation(summary = "读取送审内容图片")
    public ResponseEntity<Resource> ticketImage(@PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return tickets.image(id, fileId).toResponse();
    }

    @PostMapping("/content-reviews/{id}/approve")
    @Operation(summary = "核准送审内容")
    public ApiResponse<ReviewTicketView> approve(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), true, null)));
    }

    @PostMapping("/content-reviews/{id}/reject")
    @Operation(summary = "驳回送审内容")
    public ApiResponse<ReviewTicketView> reject(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody ReviewReason body) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), false, body.reason())));
    }
}
