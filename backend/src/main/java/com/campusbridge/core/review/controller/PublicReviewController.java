package com.campusbridge.core.review.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.review.dto.view.PublicReviewView;
import com.campusbridge.core.review.dto.view.ReviewSummary;
import com.campusbridge.core.review.service.ReviewService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/{userId}")
@RequiredArgsConstructor
@Validated
public class PublicReviewController {
    private final ReviewService reviews;

    @GetMapping("/reviews")
    public ApiResponse<PagedResult<PublicReviewView>> list(@PathVariable long userId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success(reviews.publicReviews(userId, page, size));
    }

    @GetMapping("/review-summary")
    public ApiResponse<ReviewSummary> summary(@PathVariable long userId) {
        return ApiResponse.success(reviews.publicSummary(userId));
    }
}
