package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.dto.query.UserSearchQuery;
import com.campusbridge.core.account.dto.view.UserSearchView;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户资料")
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserSearchController {
    private final AccountReadService accounts;

    @GetMapping("/search")
    @Operation(summary = "按昵称搜索已启用用户")
    public ApiResponse<PagedResult<UserSearchView>> searchUsers(@Valid @ModelAttribute UserSearchQuery query) {
        return ApiResponse.success(accounts.search(query.getKeyword(), query.getPage(), query.getSize()));
    }
}
