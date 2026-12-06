package com.campusbridge.core.chat.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.chat.dto.view.ChatTicketView;
import com.campusbridge.core.chat.service.ChatTicketService;
import com.campusbridge.core.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "私聊")
@RestController
@RequiredArgsConstructor
public class ChatTicketController {
    private final ChatTicketService tickets;

    @PostMapping("/api/v1/chat/ws-ticket")
    @Operation(summary = "签发一次性私聊连接票据")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ResponseEntity<ApiResponse<ChatTicketView>> issue(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        var ticket = new ChatTicketView(tickets.issue(principal.getUserId(), principal.getSid()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(ticket));
    }
}
