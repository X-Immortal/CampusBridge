package com.campusbridge.chat.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.chat.service.BlockService;

import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.chat.dto.view.BlockStatusView;
import com.campusbridge.chat.dto.view.UserBlockView;
import com.campusbridge.account.security.UserPrincipal;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "私聊")
@RestController
@RequestMapping("/blocks")
@RequiredArgsConstructor
public class BlockController {
    private final BlockService blockService;

    @PostMapping("/{blockedUserId}")
    @Operation(summary = "拉黑用户")
    public ApiResponse<BlockStatusView> blockUser(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long blockedUserId) {
        return ApiResponse.success(blockService.blockUser(principal.getUserId(), blockedUserId));
    }

    @DeleteMapping("/{blockedUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "解除拉黑")
    public void unblockUser(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long blockedUserId) {
        blockService.unblockUser(principal.getUserId(), blockedUserId);
    }

    @GetMapping
    @Operation(summary = "查询本人拉黑列表")
    public ApiResponse<List<UserBlockView>> getBlockedUsers(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(blockService.getBlockedUsers(principal.getUserId()));
    }

    @GetMapping("/check/{targetUserId}")
    @Operation(summary = "查询本人对目标用户的拉黑状态")
    public ApiResponse<BlockStatusView> checkBlock(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long targetUserId) {
        return ApiResponse.success(blockService.checkBlock(principal.getUserId(), targetUserId));
    }
}
