package com.campusbridge.core.task.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.FulfillmentDetailView;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.dto.view.MyFulfillmentView;
import com.campusbridge.core.task.enums.FulfillmentRole;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务与履约")
@RestController
@RequiredArgsConstructor
public class FulfillmentController {
    private final TaskFulfillmentReadService fulfillments;

    @GetMapping("/api/v1/users/me/fulfillments")
    @Operation(summary = "查询本人参与的履约")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<MyFulfillmentView>> listMyFulfillments(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) FulfillmentRole role,
            @RequestParam(required = false) FulfillmentStatus status,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(fulfillments.mine(principal.getUserId(), role, status, query));
    }

    @GetMapping("/api/v1/tasks/{taskId}/fulfillments")
    @Operation(summary = "查询有权查看的任务履约")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<List<FulfillmentView>> listTaskFulfillments(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long taskId) {
        return ApiResponse.success(fulfillments.readable(taskId, principal.getUserId()));
    }

    @GetMapping("/api/v1/fulfillments/{fulfillmentId}")
    @Operation(summary = "读取单次履约详情")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<FulfillmentDetailView> getFulfillmentDetail(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long fulfillmentId) {
        return ApiResponse.success(fulfillments.detail(fulfillmentId, principal.getUserId()));
    }
}
