package com.campusbridge.core.review.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.review.dto.view.PublicReviewView;
import com.campusbridge.core.review.dto.view.ReviewSummary;
import com.campusbridge.core.review.service.ReviewService;
import jakarta.validation.constraints.Positive;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "公开评价")
@RestController
@RequestMapping("/api/v1/users/{userId}")
@RequiredArgsConstructor
public class PublicReviewController {
    private final ReviewService reviews;

    @GetMapping("/reviews")
    @Operation(summary = "分页查询用户收到的评价")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<PagedResult<PublicReviewView>> list(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(reviews.publicReviews(userId, query.getPage(), query.getSize()));
    }

    @GetMapping("/review-summary")
    @Operation(summary = "查询用户履约评价摘要")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<ReviewSummary> summary(@PathVariable @Positive long userId) {
        return ApiResponse.success(reviews.publicSummary(userId));
    }
}
