package com.campusbridge.core.chat.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "一次性 WebSocket 握手票据")
public record ChatTicketView(String ticket) {
}
