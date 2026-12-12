package com.campusbridge.community.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.query.PostQuery;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.service.PostService;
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
@RequestMapping("/users/me/posts")
@RequiredArgsConstructor
public class MyPostController {
    private final PostService posts;

    @GetMapping
    @Operation(summary = "分页查询本人帖子")
    public ApiResponse<PagedResult<PostView>> listMyPosts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PostQuery query) {
        return ApiResponse.success(posts.listByAuthor(principal.getUserId(), principal.getUserId(), false,
                query.getKeyword(), query.getTag(), query.getStatus(), query.getPage(), query.getSize()));
    }
}
