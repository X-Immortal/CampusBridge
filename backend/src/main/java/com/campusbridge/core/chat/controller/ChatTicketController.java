package com.campusbridge.core.chat.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.chat.ws.ChatTickets;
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
    private final ChatTickets tickets;

    public record Ticket(String ticket) {
    }

    @PostMapping("/api/v1/chat/ws-ticket")
    public ResponseEntity<ApiResponse<Ticket>> issue(@AuthenticationPrincipal UserPrincipal principal) {
        Ticket ticket = new Ticket(tickets.issue(principal.getUserId(), principal.getSid()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(ticket));
    }
}
