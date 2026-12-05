package com.campusbridge.core.community.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.community.dto.view.PostDetailView;
import com.campusbridge.core.community.service.PostService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminPostController {
    private final PostService posts;

    @GetMapping("/api/v1/admin/posts/{id}")
    public ApiResponse<PostDetailView> archive(@PathVariable @Positive long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(posts.getAdminDetail(id, principal.getUserId()));
    }
}
