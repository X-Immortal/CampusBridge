package com.campusbridge.core.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.community.dto.request.CreatePostInteractionRequest;
import com.campusbridge.core.community.dto.view.PinnedReplyView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.PostInteractionView;
import com.campusbridge.core.community.enums.PostInteractionType;
import com.campusbridge.core.community.service.InteractionService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "校园社区")
@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
public class InteractionController {
    private final InteractionService interactionService;

    @PostMapping("/{postId}/interactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "添加帖子点赞或收藏")
    public ApiResponse<PostInteractionView> createInteraction(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestBody CreatePostInteractionRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(interactionService.createInteraction(currentUserId, postId, request));
    }

    @DeleteMapping("/{postId}/interactions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消帖子点赞或收藏")
    public void cancelInteraction(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @RequestParam PostInteractionType type) {
        Long currentUserId = principal.getUserId();
        interactionService.cancelInteraction(currentUserId, postId, type);
    }

    @PostMapping("/{postId}/replies/{replyId}/pin")
    @Operation(summary = "置顶帖子回复")
    public ApiResponse<PinnedReplyView> pinReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @PathVariable @Positive Long replyId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(interactionService.pinReply(currentUserId, postId, replyId));
    }

    @DeleteMapping("/{postId}/pin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消回复置顶")
    public void unpinReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId) {
        interactionService.unpinReply(principal.getUserId(), postId);
    }

    @PostMapping("/{postId}/replies/{replyId}/like")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "点赞回复")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<PostInteractionView> likeReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId, @PathVariable @Positive Long replyId) {
        return ApiResponse.success(interactionService.likeReply(principal.getUserId(), postId, replyId));
    }

    @DeleteMapping("/{postId}/replies/{replyId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消回复点赞")
    public void unlikeReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId, @PathVariable @Positive Long replyId) {
        interactionService.unlikeReply(principal.getUserId(), postId, replyId);
    }

    @GetMapping("/marked")
    @Operation(summary = "查询本人收藏的帖子")
    public ApiResponse<List<PostView>> getMarkedPosts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "按完整话题标签筛选") @RequestParam(required = false) String tag) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(interactionService.getMarkedPosts(currentUserId, tag));
    }
}
