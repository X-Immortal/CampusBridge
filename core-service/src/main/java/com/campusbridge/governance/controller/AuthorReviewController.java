package com.campusbridge.governance.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.governance.dto.view.AuthorReviewView;
import com.campusbridge.governance.service.ReviewTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容治理")
@RestController
@RequiredArgsConstructor
public class AuthorReviewController {
    private final ReviewTicketService tickets;

    @GetMapping("/users/me/content-reviews/{targetType}/{targetId}")
    @Operation(summary = "查看本人任务或帖子的最近一次审核结果")
    public ApiResponse<AuthorReviewView> getMyContentReview(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable ContentTarget targetType, @PathVariable @Positive long targetId) {
        return ApiResponse.success(tickets.latestForAuthor(principal.getUserId(), targetType, targetId));
    }
}
