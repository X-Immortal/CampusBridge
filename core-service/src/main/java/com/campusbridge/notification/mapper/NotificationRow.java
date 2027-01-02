package com.campusbridge.notification.mapper;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.notification.dto.view.NotificationView.NotificationActor;
import com.campusbridge.notification.dto.view.NotificationView.NotificationReply;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.entity.Notification;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NotificationRow extends Notification {
    private String nickname;
    private UUID avatarFileId;
    private boolean following;
    private boolean followsYou;
    private boolean canFollow;
    private String subjectTitle;
    private UUID rootId;
    private String replyContent;
    private UUID parentId;
    private String parentContent;
    private UUID thumbnailId;
    private boolean canReply;
    private boolean targetUnavailable;

    public NotificationView toView(ApiPaths paths) {
        var actor = nickname == null ? null : new NotificationActor(getActorId(), nickname,
                paths.avatar(getActorId(), avatarFileId), following, followsYou, canFollow);
        var reply = replyContent == null ? null : new NotificationReply(getReplyId(), rootId, replyContent,
                parentId, parentContent, thumbnailId == null ? null : paths.postImage(getRelatedId(), thumbnailId),
                canReply);
        return new NotificationView(getId(), getType(), getTitle(), getContent(), getRelatedType(), getRelatedId(),
                getReadAt(), getCreatedAt(), actor, subjectTitle, reply, targetUnavailable, getNegotiationId(),
                getApplicationId(), getProofId());
    }
}
