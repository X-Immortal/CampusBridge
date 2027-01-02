package com.campusbridge.common.web;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class ApiPaths {
    private final String prefix;

    public ApiPaths(@Value("${server.servlet.context-path:}") String contextPath) {
        String path = contextPath.strip().replaceAll("^/+|/+$", "");
        this.prefix = path.isEmpty() ? "" : "/" + path;
    }

    public String serverUrl() {
        return prefix.isEmpty() ? "/" : prefix;
    }

    public String avatar(UUID userId, UUID avatarFileId) {
        return avatarFileId == null ? null : prefix + "/users/" + userId + "/avatar";
    }

    public String postImage(UUID postId, UUID fileId) {
        return prefix + "/posts/" + postId + "/images/" + fileId;
    }

    public String verificationImage(UUID verificationId) {
        return prefix + "/verifications/" + verificationId + "/image";
    }

    public String messageImage(UUID conversationId, UUID messageId, UUID fileId) {
        return prefix + "/conversations/" + conversationId + "/messages/" + messageId + "/images/" + fileId;
    }

    public String disputeImage(UUID disputeId, UUID fileId) {
        return prefix + "/disputes/" + disputeId + "/images/" + fileId;
    }

    public String completionImage(UUID taskId, UUID proofId, UUID fileId) {
        return prefix + "/tasks/" + taskId + "/completion/" + proofId + "/images/" + fileId;
    }

    public String refreshCookiePath() {
        return prefix + "/auth";
    }
}
