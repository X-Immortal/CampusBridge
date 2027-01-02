package com.campusbridge.community.dto.view;

import com.campusbridge.file.dto.view.FileView;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PostDetailView(PostView post, Boolean likedByCurrentUser,
                             Boolean markedByCurrentUser, @Nullable UUID pinnedReplyId, @Nullable ReplyView pinnedReply,
                             List<FileView> images) {
}
