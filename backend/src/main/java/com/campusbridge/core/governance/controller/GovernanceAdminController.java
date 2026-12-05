package com.campusbridge.core.governance.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.dto.ModerationDecisionView;
import com.campusbridge.core.governance.dto.ReportGroup;
import com.campusbridge.core.governance.dto.ReportView;
import com.campusbridge.core.governance.dto.ResolveReports;
import com.campusbridge.core.governance.dto.ReviewReason;
import com.campusbridge.core.governance.dto.ReviewTicketView;
import com.campusbridge.core.governance.enums.ReportState;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import jakarta.validation.Valid;
import java.util.function.Function;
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
    public ApiResponse<PagedResult<ReportView>> reports(@RequestParam(required = false) ReportState status,
            @RequestParam(required = false) ReportTarget targetType, @RequestParam(required = false) Long targetId,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(mapPage(reports.list(null, status, targetType, targetId, page, size),
                ReportView::from));
    }

    @GetMapping("/reports/targets")
    public ApiResponse<PagedResult<ReportGroup>> groups(@RequestParam(defaultValue = "PENDING") ReportState status,
            @RequestParam(required = false) ReportTarget targetType,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(reports.groups(status, targetType, page, size));
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<ReportView> report(@PathVariable long id) {
        return ApiResponse.success(ReportView.from(reports.get(id)));
    }

    @GetMapping("/reports/{id}/images/{fileId}")
    public ResponseEntity<Resource> reportImage(@PathVariable long id, @PathVariable long fileId) {
        return reports.image(id, fileId).toResponse();
    }

    @PostMapping("/reports/{id}/resolve")
    public ApiResponse<ModerationDecisionView> resolve(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable long id, @Valid @RequestBody ResolveReports request) {
        return ApiResponse.success(ModerationDecisionView.from(reports.resolve(id, admin.getUserId(), request)));
    }

    @GetMapping("/moderation-decisions/{id}")
    public ApiResponse<ModerationDecisionView> decision(@PathVariable long id) {
        return ApiResponse.success(ModerationDecisionView.from(reports.decision(id)));
    }

    @GetMapping("/content-reviews")
    public ApiResponse<PagedResult<ReviewTicketView>> tickets(@RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) ContentTarget targetType,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(mapPage(tickets.list(status, targetType, page, size), ReviewTicketView::from));
    }

    @GetMapping("/content-reviews/{id}")
    public ApiResponse<ReviewTicketView> ticket(@PathVariable long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.get(id)));
    }

    @GetMapping("/content-reviews/{id}/images/{fileId}")
    public ResponseEntity<Resource> ticketImage(@PathVariable long id, @PathVariable long fileId) {
        return tickets.image(id, fileId).toResponse();
    }

    @PostMapping("/content-reviews/{id}/approve")
    public ApiResponse<ReviewTicketView> approve(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable long id) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), true, null)));
    }

    @PostMapping("/content-reviews/{id}/reject")
    public ApiResponse<ReviewTicketView> reject(@AuthenticationPrincipal UserPrincipal admin,
            @PathVariable long id, @Valid @RequestBody ReviewReason body) {
        return ApiResponse.success(ReviewTicketView.from(tickets.decide(id, admin.getUserId(), false, body.reason())));
    }

    private static <T, V> PagedResult<V> mapPage(PagedResult<T> page, Function<T, V> mapper) {
        return new PagedResult<>(page.getItems().stream().map(mapper).toList(), page.getPage(), page.getSize(),
                page.getTotal());
    }
}
