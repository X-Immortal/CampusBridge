package com.campusbridge.core.review.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.review.dto.view.ReviewView;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "履约评价")
@RestController
@RequestMapping("/api/v1/tasks/{taskId}/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "提交履约评价")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    public ApiResponse<ReviewView> createReview(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CreateReviewRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(ReviewView.from(reviewService.createReview(currentUserId, taskId, request)));
    }

    @GetMapping
    @Operation(summary = "查询任务履约评价")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<List<ReviewView>> listReviews(
            @PathVariable @Positive Long taskId,
            @RequestParam(required = false) @Positive Long fulfillmentId,
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(reviewService.listReviews(taskId, principal.getUserId(), fulfillmentId));
    }
}
