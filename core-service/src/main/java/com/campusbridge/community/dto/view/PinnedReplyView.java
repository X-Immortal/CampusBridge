package com.campusbridge.community.dto.view;

import java.util.UUID;

public record PinnedReplyView(UUID postId, UUID pinnedReplyId) {
}
