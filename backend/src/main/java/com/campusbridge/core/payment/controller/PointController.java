package com.campusbridge.core.payment.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction;
import com.campusbridge.core.payment.service.PointService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/points")
public class PointController {
    private final PointService service;

    @GetMapping
    public ApiResponse<PointAccount> account(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(service.account(principal.getUserId()));
    }

    @PostMapping("/check-ins")
    public ApiResponse<PointAccount> checkIn(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(service.checkIn(principal.getUserId()));
    }

    @GetMapping("/transactions")
    public ApiResponse<List<PointTransaction>> transactions(@AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @Positive Long before, @RequestParam(defaultValue = "20") @Min(1)
            @Max(100) int size) {
        return ApiResponse.success(service.transactions(principal.getUserId(), before, size));
    }
}
