package com.campusbridge.core.governance.controller;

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

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class GovernanceAdminController {
    private final ReportDecisionService reports;
    private final ReviewTicketService tickets;

    @GetMapping("/reports")
    public ApiResponse<PagedResult<ReportView>> reports(@Valid @ModelAttribute AdminReportQuery query) {
        return ApiResponse.success(reports.list(null, query.getStatus(), query.getTargetType(),
                query.getTargetId(), query.getPage(), query.getSize()).map(ReportView::from));
    }

    @GetMapping("/reports/targets")
    public ApiResponse<PagedResult<ReportGroup>> groups(@Valid @ModelAttribute ReportGroupQuery query) {
        return ApiResponse.success(reports.groups(
                query.getStatus(), query.getTargetType(), query.getPage(), query.getSize()));
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<ReportView> report(@PathVariable @Positive long id) {
        return ApiResponse.success(ReportView.from(reports.get(id)));
    }

    @GetMapping("/reports/{id}/images/{fileId}")
    public ResponseEntity<Resource> reportImage(@PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return reports.image(id, fileId).toResponse();
    }

    @PostMapping("/reports/{id}/dismiss")
    public ApiResponse<ModerationDecisionView> dismiss(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody(required = false) DismissReportRequest request) {
        String note = request == null ? null : request.decisionNote();
        return ApiResponse.success(ModerationDecisionView.from(reports.dismiss(id, admin.getUserId(), note)));
    }

    @PostMapping("/reports/{id}/punish")
    public ApiResponse<ModerationDecisionView> punish(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody PunishReportRequest request) {
        return ApiResponse.success(ModerationDecisionView.from(reports.punish(id, admin.getUserId(),
                request.severity(), request.decisionNote(), request.disableAccount())));
    }

    @GetMapping("/moderation-decisions/{id}")
    public ApiResponse<ModerationDecisionView> decision(@PathVariable @Positive long id) {
        return ApiResponse.success(ModerationDecisionView.from(reports.decision(id)));
    }

    @GetMapping("/content-reviews")
    public ApiResponse<PagedResult<ReviewTicketView>> tickets(@Valid @ModelAttribute ReviewTicketQuery query) {
        return ApiResponse.success(tickets.list(query.getStatus(), query.getTargetType(),
                query.getPage(), query.getSize()).map(ReviewTicketView::from));
    }

    @GetMapping("/content-reviews/{id}")
    public ApiResponse<ReviewTicketView> ticket(@PathVariable @Positive long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.get(id)));
    }

    @GetMapping("/content-reviews/{id}/images/{fileId}")
    public ResponseEntity<Resource> ticketImage(@PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return tickets.image(id, fileId).toResponse();
    }

    @PostMapping("/content-reviews/{id}/approve")
    public ApiResponse<ReviewTicketView> approve(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), true, null)));
    }

    @PostMapping("/content-reviews/{id}/reject")
    public ApiResponse<ReviewTicketView> reject(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable @Positive long id, @Valid @RequestBody ReviewReason body) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), false, body.reason())));
    }
}
