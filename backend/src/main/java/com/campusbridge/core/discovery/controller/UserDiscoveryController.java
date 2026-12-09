package com.campusbridge.core.discovery.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.UserHomepageView;
import com.campusbridge.core.community.dto.query.PostQuery;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.discovery.service.UserDiscoveryService;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户资料")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserDiscoveryController {
    private final UserDiscoveryService users;

    @GetMapping("/{userId}/profile")
    @Operation(summary = "读取用户公开主页")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<UserHomepageView> getUserHomepage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal viewer,
            @PathVariable @Positive Long userId) {
        return ApiResponse.success(users.getUserHomepage(userId, viewer == null ? null : viewer.getUserId()));
    }

    @GetMapping("/{userId}/posts")
    @Operation(summary = "分页查询用户公开帖子")
    public ApiResponse<PagedResult<PostView>> publicPosts(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PostQuery query) {
        return ApiResponse.success(users.publicPosts(userId, query.getKeyword(), query.getTag(), query.getStatus(),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/{userId}/tasks")
    @Operation(summary = "分页查询用户公开发单记录")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<PagedResult<PublicTaskSummary>> publicTasks(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(users.publicTasks(userId, query.getPage(), query.getSize()));
    }
}
