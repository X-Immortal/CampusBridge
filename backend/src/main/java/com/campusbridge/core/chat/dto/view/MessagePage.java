package com.campusbridge.core.chat.dto.view;

import com.campusbridge.core.chat.entity.Message;
import java.util.List;

public record MessagePage(List<Message> items, boolean hasMore) {
}
