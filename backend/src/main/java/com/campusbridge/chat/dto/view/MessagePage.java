package com.campusbridge.chat.dto.view;

import java.util.List;

public record MessagePage(List<MessageView> items, boolean hasMore) {
}
