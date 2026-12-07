package com.campusbridge.core.community.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.dto.view.MyReplyPostView;
import com.campusbridge.core.community.dto.view.PostDetailView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostStatus;

import com.campusbridge.core.file.dto.view.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface PostService {
    PostView createPost(Long userId, CreatePostRequest request);

    PostView createPost(Long userId, CreatePostRequest request, List<MultipartFile> files);

    FileContent readImage(Long postId, Long fileId, Long currentUserId);

    PagedResult<PostView> listPosts(
            String keyword, PostCategory category, PostStatus status, int page, int size);

    PagedResult<MyReplyPostView> listPostsRepliedByUser(
            Long userId, String keyword, PostCategory category, PostStatus status, int page, int size);

    List<PostView> hotPosts(int limit);

    List<PostView> recentPublishedPosts(int limit);

    List<PostCategory> preferredCategories(long userId, int limit);

    PostDetailView detail(long postId, Long viewer, boolean archive);

    PagedResult<ReplyView> listReplies(long postId, Long viewer, int page, int size, boolean archive);

    PostView updatePost(Long userId, Long postId, UpdatePostRequest request);

    PostView closePost(Long userId, Long postId);

    PostView reopenPost(Long userId, Long postId);

    void deletePost(Long userId, Long postId);
}
