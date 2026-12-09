package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.dto.query.AdminUserQuery;
import com.campusbridge.core.account.dto.request.DisableAccountRequest;
import com.campusbridge.core.account.dto.view.AdminUserView;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "后台用户管理")
@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminUserController {
    private final AccountAdminService accounts;

    @GetMapping
    @Operation(summary = "分页检索用户账号")
    public ApiResponse<PagedResult<AdminUserView>> listAdminUsers(@Valid @ModelAttribute AdminUserQuery query) {
        return ApiResponse.success(accounts.list(query.getKeyword(), query.getEnabled(), query.getVerified(),
                query.getPage(), query.getSize()));
    }

    @PostMapping("/{userId}/disable")
    @Operation(summary = "封禁用户账号")
    public ApiResponse<Void> disableUser(@PathVariable @Positive long userId,
                                     @Valid @RequestBody DisableAccountRequest request) {
        accounts.disable(userId, request.days(), request.reason());
        return ApiResponse.success();
    }

    @PostMapping("/{userId}/enable")
    @Operation(summary = "手动解禁用户账号")
    public ApiResponse<Void> enableUser(@PathVariable @Positive long userId) {
        accounts.enable(userId);
        return ApiResponse.success();
    }
}
