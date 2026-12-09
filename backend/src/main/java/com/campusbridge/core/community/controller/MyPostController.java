package com.campusbridge.core.community.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.community.dto.query.PostQuery;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.service.PostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "校园社区")
@RestController
@RequestMapping("/api/v1/users/me/posts")
@RequiredArgsConstructor
public class MyPostController {
    private final PostService posts;

    @GetMapping
    @Operation(summary = "分页查询本人帖子")
    public ApiResponse<PagedResult<PostView>> listMyPosts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PostQuery query) {
        return ApiResponse.success(posts.listByAuthor(principal.getUserId(), false,
                query.getKeyword(), query.getTag(), query.getStatus(), query.getPage(), query.getSize()));
    }
}
