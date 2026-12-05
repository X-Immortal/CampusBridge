package com.campusbridge.core.chat.controller;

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

@RestController
@RequiredArgsConstructor
public class ChatTicketController {
    private final ChatTicketService tickets;

    @PostMapping("/api/v1/chat/ws-ticket")
    public ResponseEntity<ApiResponse<ChatTicketView>> issue(@AuthenticationPrincipal UserPrincipal principal) {
        var ticket = new ChatTicketView(tickets.issue(principal.getUserId(), principal.getSid()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(ticket));
    }
}
