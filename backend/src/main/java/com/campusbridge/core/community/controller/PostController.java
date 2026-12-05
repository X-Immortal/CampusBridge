package com.campusbridge.core.community.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.community.dto.query.PostQuery;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.dto.view.MyReplyPostView;
import com.campusbridge.core.community.dto.view.PostDetailView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.community.service.ReplyService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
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

@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
public class PostController {
    private final PostService postService;
    private final ReplyService replyService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostView> createPost(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePostRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.createPost(currentUserId, request));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostView> createPostWithImages(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestPart("data") CreatePostRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.success(postService.createPost(
                principal.getUserId(), request, files == null ? List.of() : files));
    }

    @GetMapping("/{postId}/images/{fileId}")
    public ResponseEntity<Resource> readImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @PathVariable @Positive Long fileId) {
        return postService.readImage(postId, fileId, principal == null ? null : principal.getUserId()).toResponse();
    }

    @GetMapping
    public ApiResponse<PagedResult<PostView>> listPosts(
            @Valid @ModelAttribute PostQuery query) {
        return ApiResponse.success(postService.listPosts(
                query.getKeyword(), query.getCategory(), query.getStatus(), query.getPage(), query.getSize()));
    }

    @GetMapping("/replied")
    public ApiResponse<PagedResult<MyReplyPostView>> listMyRepliedPosts(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PostQuery query) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.listPostsRepliedByUser(
                currentUserId, query.getKeyword(), query.getCategory(), query.getStatus(),
                query.getPage(), query.getSize()));
    }

    @GetMapping("/{postId}")
    public ApiResponse<PostDetailView> getPostDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId) {
        Long currentUserId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(postService.getPostDetail(postId, currentUserId));
    }

    @PutMapping("/{postId}")
    public ApiResponse<PostView> updatePost(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestBody UpdatePostRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(postService.updatePost(currentUserId, postId, request));
    }

    @PostMapping("/{postId}/close")
    public ApiResponse<PostView> closePost(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable @Positive Long postId) {
        return ApiResponse.success(postService.closePost(principal.getUserId(), postId));
    }

    @PostMapping("/{postId}/reopen")
    public ApiResponse<PostView> reopenPost(@AuthenticationPrincipal UserPrincipal principal,
                                            @PathVariable @Positive Long postId) {
        return ApiResponse.success(postService.reopenPost(principal.getUserId(), postId));
    }

    @DeleteMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ApiResponse<Void> deletePost(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId) {
        Long currentUserId = principal.getUserId();
        postService.deletePost(currentUserId, postId);
        return ApiResponse.success();
    }

    @PostMapping("/{postId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReplyView> createReply(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long postId,
            @Valid @RequestBody CreateReplyRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(replyService.createReply(currentUserId, postId, request));
    }
}
