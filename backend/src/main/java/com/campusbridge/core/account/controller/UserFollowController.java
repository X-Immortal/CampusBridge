package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.dto.view.UserFollowView;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.account.service.UserFollowService;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户关注")
@RestController
@RequestMapping("/api/v1/users/{userId}")
@RequiredArgsConstructor
public class UserFollowController {
    private final UserFollowService follows;

    @PostMapping("/follow")
    @Operation(summary = "关注用户")
    public ApiResponse<Void> follow(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                    @PathVariable @Positive long userId) {
        follows.follow(principal.getUserId(), userId);
        return ApiResponse.success();
    }

    @DeleteMapping("/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消关注用户")
    public void unfollow(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                         @PathVariable @Positive long userId) {
        follows.unfollow(principal.getUserId(), userId);
    }

    @GetMapping("/following")
    @Operation(summary = "分页查询用户关注列表")
    public ApiResponse<PagedResult<UserFollowView>> following(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(follows.following(userId, query.getPage(), query.getSize()));
    }

    @GetMapping("/followers")
    @Operation(summary = "分页查询用户粉丝列表")
    public ApiResponse<PagedResult<UserFollowView>> followers(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(follows.followers(userId, query.getPage(), query.getSize()));
    }
}
