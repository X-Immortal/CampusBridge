package com.campusbridge.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.notification.dto.view.NotificationUnreadView;
import com.campusbridge.notification.service.NotificationService;
import com.campusbridge.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "站内通知")
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "分页查询本人通知")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<NotificationView>> list(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute NotificationQuery query) {
        return ApiResponse.success(notificationService.list(
                principal.getUserId(), query));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "查询未读通知数")
    public ApiResponse<NotificationUnreadView> unreadCount(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(notificationService.countUnread(principal.getUserId()));
    }

    @GetMapping("/{notificationId}")
    @Operation(summary = "读取本人单条通知")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<NotificationView> getNotification(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long notificationId) {
        return ApiResponse.success(notificationService.get(principal.getUserId(), notificationId));
    }

    @DeleteMapping("/{notificationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除本人单条通知")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public void deleteNotification(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long notificationId) {
        notificationService.delete(principal.getUserId(), notificationId);
    }

    @PostMapping("/{notificationId}/read")
    @Operation(summary = "标记指定通知已读")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<NotificationView> markRead(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long notificationId) {
        return ApiResponse.success(notificationService.markRead(
                principal.getUserId(), notificationId));
    }

    @PostMapping("/read-all")
    @Operation(summary = "标记全部通知已读", description = "返回本次由未读变为已读的通知数量和编号。")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<ReadAllNotificationsView> markAllRead(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(notificationService.markAllRead(
                principal.getUserId()));
    }
}
