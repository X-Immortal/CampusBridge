package com.campusbridge.discovery.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.discovery.service.HomeService;
import com.campusbridge.account.security.UserPrincipal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "内容发现")
@RestController
@RequestMapping("/home")
@RequiredArgsConstructor
public class HomeController {
    private final HomeService homeService;

    @GetMapping("/recommendations")
    @Operation(summary = "查询首页推荐内容")
    public ApiResponse<HomeRecommendationsView> getRecommendations(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        UUID userId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(homeService.getRecommendations(userId));
    }
}
