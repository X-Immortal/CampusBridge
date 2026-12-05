package com.campusbridge.core.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.account.dto.view.AvatarView;
import com.campusbridge.core.account.dto.view.UserHomepageView;
import com.campusbridge.core.account.dto.view.UserProfileView;
import com.campusbridge.core.account.dto.view.UserView;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "用户资料")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserProfileService userProfileService;

    @GetMapping("/me")
    @Operation(summary = "查询当前账号")
    public ApiResponse<UserView> getCurrentUser(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.getCurrentUser(currentUserId));
    }

    @GetMapping("/me/profile")
    @Operation(summary = "查询本人资料")
    public ApiResponse<UserProfileView> getMyProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.getMyProfile(currentUserId));
    }

    @PutMapping("/me/profile")
    @Operation(summary = "更新本人公开资料")
    public ApiResponse<UserProfileView> updateMyProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateUserProfileRequest requestBody) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.updateMyProfile(currentUserId, requestBody));
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "读取用户公开主页")
    public ApiResponse<UserHomepageView> getUserHomepage(@PathVariable @Positive Long userId) {
        return ApiResponse.success(userProfileService.getUserHomepage(userId));
    }

    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传本人头像")
    public ApiResponse<AvatarView> uploadAvatar(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @RequestPart("file") MultipartFile file) {
        Long currentUserId = principal.getUserId();
        String avatarUrl = userProfileService.updateAvatar(currentUserId, file);
        return ApiResponse.success(new AvatarView(avatarUrl));
    }

    @GetMapping("/{userId}/avatar")
    @Operation(summary = "读取用户头像")
    public ResponseEntity<Resource> readAvatar(@PathVariable @Positive Long userId) {
        return userProfileService.readAvatar(userId).toResponse();
    }

    @GetMapping("/{userId}/tasks")
    @Operation(summary = "分页查询用户公开发单记录")
    public ApiResponse<PagedResult<PublicTaskSummary>> publicTasks(@PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(userProfileService.publicTasks(userId, query.getPage(), query.getSize()));
    }

}
