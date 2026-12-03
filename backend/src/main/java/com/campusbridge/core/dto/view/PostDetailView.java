package com.campusbridge.core.dto.view;

import com.campusbridge.core.file.FileView;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PostDetailView {
    private PostView post;
    private List<ReplyView> replies;
    private Boolean likedByCurrentUser;
    private Boolean markedByCurrentUser;
    private Long acceptedReplyId;
    private List<FileView> attachments;
}
