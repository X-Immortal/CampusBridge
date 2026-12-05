package com.campusbridge.core.review.controller;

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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tasks/{taskId}/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReviewView> createReview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CreateReviewRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(ReviewView.from(reviewService.createReview(currentUserId, taskId, request)));
    }

    @GetMapping
    public ApiResponse<List<ReviewView>> listReviews(
            @PathVariable @Positive Long taskId, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(reviewService.listReviews(taskId, principal.getUserId()));
    }
}
