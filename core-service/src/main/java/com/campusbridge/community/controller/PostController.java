package com.campusbridge.community.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.community.dto.query.PostQuery;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.dto.view.MyReplyPostView;
import com.campusbridge.community.dto.view.PostDetailView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.dto.view.ReplyLocation;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.community.service.PostService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "校园社区")
@RestController
@RequestMapping("/posts")
@RequiredArgsConstructor
public class PostController {
    private final PostService postService;
    private final ReplyService replyService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发布纯文字帖子")
    public ApiResponse<PostView> createPost(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePostRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.createPost(currentUserId, request));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发布图文帖子")
    public ApiResponse<PostView> createPostWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestPart("data") CreatePostRequest request,
            @RequestPart(value = "files", required = false) @Size(max = 9) List<MultipartFile> files) {
        return ApiResponse.success(postService.createPost(
                principal.getUserId(), request, files == null ? List.of() : files));
    }

    @GetMapping("/{postId}/images/{fileId}")
    @Operation(summary = "读取帖子图片")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ResponseEntity<Resource> readImage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @PathVariable @Positive Long fileId) {
        return postService.readImage(postId, fileId, principal == null ? null : principal.getUserId()).toResponse();
    }

    @GetMapping
    @Operation(summary = "分页查询公开帖子")
    public ApiResponse<PagedResult<PostView>> listPosts(
            @Valid @ModelAttribute PostQuery query) {
        return ApiResponse.success(postService.listPosts(
                query.getKeyword(), query.getTag(), query.getStatus(), query.getPage(), query.getSize()));
    }

    @GetMapping("/replied")
    @Operation(summary = "查询本人回复过的帖子")
    public ApiResponse<PagedResult<MyReplyPostView>> listMyRepliedPosts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PostQuery query) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.listPostsRepliedByUser(
                currentUserId, query.getKeyword(), query.getTag(), query.getStatus(),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/tags/recommended")
    @Operation(summary = "查询公开帖子的常用话题标签")
    public ApiResponse<List<String>> recommendedTags() {
        return ApiResponse.success(postService.recommendedTags());
    }

    @GetMapping("/{postId}")
    @Operation(summary = "读取帖子详情")
    public ApiResponse<PostDetailView> getPostDetail(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId) {
        Long currentUserId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(postService.detail(postId, currentUserId, false));
    }

    @PutMapping(value = "/{postId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "updatePost", summary = "编辑帖子文案、话题标签与配图")
    public ApiResponse<PostView> updatePost(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestBody UpdatePostRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.updatePost(currentUserId, postId, request));
    }

    @PutMapping(value = "/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "updatePost", summary = "编辑帖子文案、话题标签与配图")
    public ApiResponse<PostView> updatePostWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestPart("data") UpdatePostRequest request,
            @RequestPart(value = "files", required = false) @Size(max = 9) List<MultipartFile> files) {
        return ApiResponse.success(postService.updatePost(principal.getUserId(), postId, request, files));
    }

    @PostMapping("/{postId}/close")
    @Operation(summary = "关闭评论")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<PostView> closePost(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable @Positive Long postId) {
        return ApiResponse.success(postService.closePost(principal.getUserId(), postId));
    }

    @PostMapping("/{postId}/reopen")
    @Operation(summary = "恢复评论")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<PostView> reopenPost(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable @Positive Long postId) {
        return ApiResponse.success(postService.reopenPost(principal.getUserId(), postId));
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除本人帖子")
    public ApiResponse<Void> deletePost(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId) {
        Long currentUserId = principal.getUserId();
        postService.deletePost(currentUserId, postId);
        return ApiResponse.success();
    }

    @GetMapping("/{postId}/replies")
    @Operation(summary = "分页读取帖子回复")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<PagedResult<ReplyView>> listReplies(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @ModelAttribute PageQuery query) {
        Long viewer = principal == null ? null : principal.getUserId();
        return ApiResponse.success(postService.listReplies(postId, viewer, query.getPage(), query.getSize(), false));
    }

    @GetMapping("/{postId}/replies/{replyId}/location")
    @Operation(summary = "定位公开讨论中的一级回复与楼内回复")
    public ApiResponse<ReplyLocation> locateReply(
            @PathVariable @Positive Long postId, @PathVariable @Positive Long replyId) {
        return ApiResponse.success(postService.locateReply(postId, replyId));
    }

    @GetMapping("/{postId}/replies/{rootReplyId}/children")
    @Operation(summary = "分页读取楼中楼回复")
    public ApiResponse<PagedResult<ReplyView>> listChildren(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId, @PathVariable @Positive Long rootReplyId,
            @Valid @ModelAttribute PageQuery query) {
        Long viewer = principal == null ? null : principal.getUserId();
        return ApiResponse.success(postService.listChildren(postId, rootReplyId, viewer,
                query.getPage(), query.getSize()));
    }

    @DeleteMapping("/{postId}/replies/{replyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除本人回复")
    public void deleteReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId, @PathVariable @Positive Long replyId) {
        replyService.deleteReply(principal.getUserId(), postId, replyId);
    }

    @PostMapping("/{postId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "提交帖子回复")
    public ApiResponse<ReplyView> createReply(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestBody CreateReplyRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(replyService.createReply(currentUserId, postId, request));
    }
}
