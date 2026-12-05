package com.campusbridge.core.chat.dto.view;

import java.util.List;

public record MessagePage(List<MessageView> items, boolean hasMore) {
}
