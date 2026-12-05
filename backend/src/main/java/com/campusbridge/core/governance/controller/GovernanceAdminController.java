package com.campusbridge.core.governance.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.dto.ReportGroup;
import com.campusbridge.core.governance.dto.ResolveReports;
import com.campusbridge.core.governance.dto.ReviewReason;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.entity.ModerationDecision;
import com.campusbridge.core.governance.entity.ReviewTicket;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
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
public class GovernanceAdminController {
    private final ReportDecisionService reports;
    private final ReviewTicketService tickets;

    @GetMapping("/reports")
    public ApiResponse<PagedResult<ContentReport>> reports(@RequestParam(required = false) ReportState status,
            @RequestParam(required = false) ReportTarget targetType, @RequestParam(required = false) Long targetId,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(reports.list(null, status, targetType, targetId, page, size));
    }

    @GetMapping("/reports/targets")
    public ApiResponse<PagedResult<ReportGroup>> groups(@RequestParam(defaultValue = "PENDING") ReportState status,
            @RequestParam(required = false) ReportTarget targetType,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(reports.groups(status, targetType, page, size));
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<ContentReport> report(@PathVariable long id) {
        return ApiResponse.success(reports.get(id));
    }

    @GetMapping("/reports/{id}/images/{fileId}")
    public ResponseEntity<Resource> reportImage(@PathVariable long id, @PathVariable long fileId) {
        return reports.image(id, fileId).toResponse();
    }

    @PostMapping("/reports/{id}/resolve")
    public ApiResponse<ModerationDecision> resolve(@AuthenticationPrincipal UserPrincipal admin, @PathVariable long id,
                                                  @Valid @RequestBody ResolveReports request) {
        return ApiResponse.success(reports.resolve(id, admin.getUserId(), request));
    }

    @GetMapping("/moderation-decisions/{id}")
    public ApiResponse<ModerationDecision> decision(@PathVariable long id) {
        return ApiResponse.success(reports.decision(id));
    }

    @GetMapping("/content-reviews")
    public ApiResponse<PagedResult<ReviewTicket>> tickets(@RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) ContentTarget targetType,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(tickets.list(status, targetType, page, size));
    }

    @GetMapping("/content-reviews/{id}")
    public ApiResponse<ReviewTicket> ticket(@PathVariable long id) {
        return ApiResponse.success(tickets.get(id));
    }

    @GetMapping("/content-reviews/{id}/images/{fileId}")
    public ResponseEntity<Resource> ticketImage(@PathVariable long id, @PathVariable long fileId) {
        return tickets.image(id, fileId).toResponse();
    }

    @PostMapping("/content-reviews/{id}/approve")
    public ApiResponse<ReviewTicket> approve(@AuthenticationPrincipal UserPrincipal admin, @PathVariable long id) {
        return ApiResponse.success(tickets.decide(id, admin.getUserId(), true, null));
    }

    @PostMapping("/content-reviews/{id}/reject")
    public ApiResponse<ReviewTicket> reject(@AuthenticationPrincipal UserPrincipal admin, @PathVariable long id,
                                           @Valid @RequestBody ReviewReason body) {
        return ApiResponse.success(tickets.decide(id, admin.getUserId(), false, body.reason()));
    }
}
