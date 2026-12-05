package com.campusbridge.core.account.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.account.dto.request.UpdateUserProfileRequest;
import com.campusbridge.core.account.dto.view.AvatarView;
import com.campusbridge.core.account.dto.view.UserHomepageView;
import com.campusbridge.core.account.dto.view.UserProfileView;
import com.campusbridge.core.account.dto.view.UserView;
import com.campusbridge.core.account.dto.view.PublicTaskSummary;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserProfileService userProfileService;

    @GetMapping("/me")
    public ApiResponse<UserView> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.getCurrentUser(currentUserId));
    }

    @GetMapping("/me/profile")
    public ApiResponse<UserProfileView> getMyProfile(@AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.getMyProfile(currentUserId));
    }

    @PutMapping("/me/profile")
    public ApiResponse<UserProfileView> updateMyProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateUserProfileRequest requestBody) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(userProfileService.updateMyProfile(currentUserId, requestBody));
    }

    @GetMapping("/{userId}/profile")
    public ApiResponse<UserHomepageView> getUserHomepage(@PathVariable Long userId) {
        return ApiResponse.success(userProfileService.getUserHomepage(userId));
    }

    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AvatarView> uploadAvatar(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") List<MultipartFile> files) {
        if (files.size() != 1) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "Submit exactly one avatar");
        }
        Long currentUserId = principal.getUserId();
        String avatarUrl = userProfileService.updateAvatar(currentUserId, files.get(0));
        return ApiResponse.success(new AvatarView(avatarUrl));
    }

    @GetMapping("/{userId}/avatar")
    public ResponseEntity<Resource> readAvatar(@PathVariable Long userId) {
        return userProfileService.readAvatar(userId).toResponse();
    }

    @GetMapping("/{userId}/tasks")
    public ApiResponse<PagedResult<PublicTaskSummary>> publicTasks(@PathVariable long userId,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(userProfileService.publicTasks(userId, page, size));
    }

}
