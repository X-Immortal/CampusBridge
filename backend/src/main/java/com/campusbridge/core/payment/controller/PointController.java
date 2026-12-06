package com.campusbridge.core.payment.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.payment.dto.query.PointTransactionQuery;
import com.campusbridge.core.payment.dto.view.PointAccountView;
import com.campusbridge.core.payment.dto.view.PointTransactionView;
import com.campusbridge.core.payment.service.PointService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "站内积分")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/points")
public class PointController {
    private final PointService service;

    @GetMapping
    @Operation(summary = "查询本人积分账户")
    public ApiResponse<PointAccountView> account(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(PointAccountView.from(service.account(principal.getUserId())));
    }

    @PostMapping("/check-ins")
    @Operation(summary = "每日签到领取积分")
    public ApiResponse<PointAccountView> checkIn(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(PointAccountView.from(service.checkIn(principal.getUserId())));
    }

    @GetMapping("/transactions")
    @Operation(summary = "分页查询本人积分流水")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<PointTransactionView>> transactions(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PointTransactionQuery query) {
        return ApiResponse.success(service.transactions(
                principal.getUserId(), query.getBefore(), query.getPage(), query.getSize()));
    }
}
