package com.campusbridge.discovery.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.CreditHistoryView;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.discovery.service.PersonalLedgerService;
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
@RequestMapping("/users/me")
@RequiredArgsConstructor
public class PersonalLedgerController {
    private final PersonalLedgerService ledger;

    @GetMapping("/frozen-tasks")
    @Operation(summary = "查询本人仍在冻结积分的任务")
    public ApiResponse<PagedResult<FrozenTaskView>> frozenTasks(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(ledger.frozenTasks(principal.getUserId(), query));
    }

    @GetMapping("/credit-history")
    @Operation(summary = "查询本人信用变动与关联记录")
    public ApiResponse<PagedResult<CreditHistoryView>> creditHistory(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(ledger.creditHistory(principal.getUserId(), query));
    }
}
