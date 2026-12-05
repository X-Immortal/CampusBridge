package com.campusbridge.core.community.dto.view;

import java.time.LocalDateTime;
import java.util.List;

public record MyReplyPostView(PostView post, List<ReplyView> replies, LocalDateTime lastReplyAt, Long replyTotal) {
}
