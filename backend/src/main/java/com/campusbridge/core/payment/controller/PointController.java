package com.campusbridge.core.payment.controller;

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

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/points")
public class PointController {
    private final PointService service;

    @GetMapping
    public ApiResponse<PointAccountView> account(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(PointAccountView.from(service.account(principal.getUserId())));
    }

    @PostMapping("/check-ins")
    public ApiResponse<PointAccountView> checkIn(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(PointAccountView.from(service.checkIn(principal.getUserId())));
    }

    @GetMapping("/transactions")
    public ApiResponse<PagedResult<PointTransactionView>> transactions(@AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute PointTransactionQuery query) {
        return ApiResponse.success(service.transactions(
                principal.getUserId(), query.getBefore(), query.getPage(), query.getSize()));
    }
}
