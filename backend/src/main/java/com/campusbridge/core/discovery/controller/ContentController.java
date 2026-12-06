package com.campusbridge.core.discovery.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.query.ContentQuery;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.discovery.service.ContentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容发现")
@RestController
@RequestMapping("/api/v1/content")
@RequiredArgsConstructor
public class ContentController {
    private final ContentService contentService;

    @GetMapping
    @Operation(summary = "查询公开帖子与招募任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<ContentItemView>> listContent(@Valid @ModelAttribute ContentQuery query) {
        return ApiResponse.success(contentService.listContent(query));
    }
}
