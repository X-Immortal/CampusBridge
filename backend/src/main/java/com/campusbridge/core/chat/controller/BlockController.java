package com.campusbridge.core.chat.controller;

import com.campusbridge.core.chat.service.BlockService;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.chat.dto.view.BlockStatusView;
import com.campusbridge.core.chat.dto.view.UserBlockView;
import com.campusbridge.core.account.security.UserPrincipal;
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

@RestController
@RequestMapping("/api/v1/blocks")
@RequiredArgsConstructor
public class BlockController {
    private final BlockService blockService;

    @PostMapping("/{blockedUserId}")
    public ApiResponse<BlockStatusView> blockUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long blockedUserId) {
        return ApiResponse.success(blockService.blockUser(principal.getUserId(), blockedUserId));
    }

    @DeleteMapping("/{blockedUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblockUser(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long blockedUserId) {
        blockService.unblockUser(principal.getUserId(), blockedUserId);
    }

    @GetMapping
    public ApiResponse<List<UserBlockView>> getBlockedUsers(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(blockService.getBlockedUsers(principal.getUserId()));
    }

    @GetMapping("/check/{targetUserId}")
    public ApiResponse<BlockStatusView> checkBlock(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long targetUserId) {
        return ApiResponse.success(blockService.checkBlock(principal.getUserId(), targetUserId));
    }
}
