package com.campusbridge.core.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.notification.stream.NotificationStreams;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "站内通知")
@RestController
@RequiredArgsConstructor
public class NotificationStreamController {
    private final NotificationStreams streams;

    @GetMapping(value = "/api/v1/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "订阅站内通知流", description = """
            connected 携带 ok。notification.created 与 notification.read 携带单条通知。
            notification.read-all 携带本次标记为已读的条数 updatedCount。
            """)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "站内通知事件流",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
                    schema = @Schema(oneOf = {String.class, NotificationView.class, ReadAllNotificationsView.class})))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ResponseEntity<SseEmitter> stream(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no")
                .body(streams.subscribe(principal.getUserId(), principal.getSid()));
    }
}
