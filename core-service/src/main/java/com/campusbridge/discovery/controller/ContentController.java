package com.campusbridge.discovery.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.query.ContentTitleQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.dto.view.ContentTitleView;
import java.util.List;
import com.campusbridge.discovery.service.ContentService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容发现")
@RestController
@RequestMapping("/content")
@RequiredArgsConstructor
public class ContentController {
    private final ContentService contentService;

    @GetMapping("/titles")
    @Operation(summary = "批量查询可见的任务、帖子、同学与回复名称")
    public ApiResponse<List<ContentTitleView>> contentTitles(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute ContentTitleQuery query) {
        return ApiResponse.success(contentService.titles(query, principal.getUserId()));
    }

    @GetMapping
    @Operation(summary = "查询公开帖子与招募任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<ContentItemView>> listContent(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute ContentQuery query) {
        UUID viewerId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(contentService.listContent(query, viewerId));
    }
}
