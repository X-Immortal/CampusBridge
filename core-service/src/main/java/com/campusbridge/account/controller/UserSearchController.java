package com.campusbridge.account.controller;

import com.campusbridge.account.dto.query.UserSearchQuery;
import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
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

@Tag(name = "用户资料")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserSearchController {
    private final AccountReadService accounts;

    @GetMapping("/search")
    @Operation(summary = "按昵称搜索已启用用户")
    public ApiResponse<PagedResult<UserSearchView>> searchUsers(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute UserSearchQuery query) {
        return ApiResponse.success(accounts.search(
                principal.getUserId(), query.getKeyword(), query.getPage(), query.getSize()));
    }
}
