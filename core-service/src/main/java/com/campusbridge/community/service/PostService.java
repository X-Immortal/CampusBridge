package com.campusbridge.community.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.dto.view.MyReplyPostView;
import com.campusbridge.community.dto.view.PostDetailView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.dto.view.ReplyLocation;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.file.dto.view.FileContent;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface PostService {
    PostView createPost(UUID userId, CreatePostRequest request);

    PostView createPost(UUID userId, CreatePostRequest request, List<MultipartFile> files);

    FileContent readImage(UUID postId, UUID fileId, UUID currentUserId);

    PagedResult<PostView> listPosts(
            String keyword, String tag, PostStatus status, int page, int size);

    PagedResult<PostView> listByAuthor(UUID authorId, UUID viewer, boolean publicOnly,
                                        String keyword, String tag, PostStatus status, int page, int size);

    PagedResult<MyReplyPostView> listPostsRepliedByUser(
            UUID userId, String keyword, String tag, PostStatus status, int page, int size);

    List<PostView> hotPosts(int limit);

    List<PostView> recentPublishedPosts(int limit);

    List<String> preferredTags(UUID userId, int limit);

    List<String> recommendedTags();

    PostDetailView detail(UUID postId, UUID viewer, boolean archive);

    ReplyLocation locateReply(UUID postId, UUID replyId);

    PagedResult<ReplyView> listReplies(UUID postId, UUID viewer, int page, int size, boolean archive);

    PagedResult<ReplyView> listChildren(UUID postId, UUID rootId, UUID viewer, int page, int size);

    PostView updatePost(UUID userId, UUID postId, UpdatePostRequest request);

    PostView updatePost(UUID userId, UUID postId, UpdatePostRequest request, List<MultipartFile> files);

    PostView closePost(UUID userId, UUID postId);

    PostView reopenPost(UUID userId, UUID postId);

    void deletePost(UUID userId, UUID postId);
}
