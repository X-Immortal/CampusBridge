package com.campusbridge.core.discovery.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.enums.ContentSort;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.discovery.service.ContentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@RequestMapping("/api/v1/content")
@RequiredArgsConstructor
public class ContentController {

    private final ContentService contentService;

    @GetMapping
    public ApiResponse<PagedResult<ContentItemView>> listContent(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Set<ContentItemType> itemTypes,
            @RequestParam(required = false) String categoryCode,
            @RequestParam(required = false) String campus,
            @RequestParam(required = false) String locationKeyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) RewardType rewardType,
            @RequestParam(required = false, defaultValue = "CREATED_AT") ContentSort sortBy,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        return ApiResponse.success(contentService.listContent(
                keyword, itemTypes, categoryCode, campus, locationKeyword,
                status, rewardType, sortBy, page, size));
    }
}
