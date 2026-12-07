package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.file.dto.view.FileView;
import java.util.List;

public record PostDetailView(PostView post, Boolean likedByCurrentUser,
                             Boolean markedByCurrentUser, Long acceptedReplyId, ReplyView acceptedReply,
                             List<FileView> images) {
}
