package com.campusbridge.community.dto.view;

import com.campusbridge.file.dto.view.FileView;
import java.util.List;

public record PostDetailView(PostView post, Boolean likedByCurrentUser,
                             Boolean markedByCurrentUser, Long pinnedReplyId, ReplyView pinnedReply,
                             List<FileView> images) {
}
