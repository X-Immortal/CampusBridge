package com.campusbridge.common.web;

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

    public String avatar(long userId, Long avatarFileId) {
        return avatarFileId == null ? null : prefix + "/users/" + userId + "/avatar";
    }

    public String postImage(long postId, long fileId) {
        return prefix + "/posts/" + postId + "/images/" + fileId;
    }

    public String verificationImage(long verificationId) {
        return prefix + "/verifications/" + verificationId + "/image";
    }

    public String messageImage(long conversationId, long messageId, long fileId) {
        return prefix + "/conversations/" + conversationId + "/messages/" + messageId + "/images/" + fileId;
    }

    public String disputeImage(long disputeId, long fileId) {
        return prefix + "/disputes/" + disputeId + "/images/" + fileId;
    }

    public String completionImage(long taskId, long proofId, long fileId) {
        return prefix + "/tasks/" + taskId + "/completion/" + proofId + "/images/" + fileId;
    }

    public String refreshCookiePath() {
        return prefix + "/auth";
    }
}
