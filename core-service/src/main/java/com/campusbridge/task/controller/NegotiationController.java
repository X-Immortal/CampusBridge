package com.campusbridge.task.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.view.NegotiationView;
import com.campusbridge.task.service.NegotiationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务与履约")
@RestController
@RequestMapping("/tasks/{taskId}/negotiations")
@RequiredArgsConstructor
public class NegotiationController {
    private final NegotiationService negotiations;

    @PostMapping
    @Operation(summary = "申请解除合作")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<NegotiationView> proposeNegotiation(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long taskId,
            @Valid @RequestBody ProposeNegotiationRequest request) {
        return ApiResponse.success(negotiations.propose(principal.getUserId(), taskId, request));
    }

    @PostMapping("/{negotiationId}/decision")
    @Operation(summary = "同意、拒绝或撤回协商申请")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<NegotiationView> handleNegotiation(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long taskId,
            @PathVariable @Positive long negotiationId, @Valid @RequestBody HandleNegotiationRequest request) {
        return ApiResponse.success(negotiations.handle(principal.getUserId(), taskId,
                negotiationId, request));
    }
}
