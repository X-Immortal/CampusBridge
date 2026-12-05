package com.campusbridge.core.discovery.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.core.discovery.service.HomeService;
import com.campusbridge.core.account.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容发现")
@RestController
@RequestMapping("/api/v1/home")
@RequiredArgsConstructor
public class HomeController {
    private final HomeService homeService;

    @GetMapping("/recommendations")
    @Operation(summary = "查询首页推荐内容")
    public ApiResponse<HomeRecommendationsView> getRecommendations(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(homeService.getRecommendations(userId));
    }
}
