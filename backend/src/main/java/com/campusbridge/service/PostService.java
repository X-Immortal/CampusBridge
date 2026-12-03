package com.campusbridge.service;

import com.campusbridge.common.PagedResult;
import com.campusbridge.dto.request.CreatePostRequest;
import com.campusbridge.dto.request.UpdatePostRequest;
import com.campusbridge.dto.view.MyReplyPostView;
import com.campusbridge.dto.view.PostDetailView;
import com.campusbridge.dto.view.PostView;
import com.campusbridge.enums.PostCategory;
import com.campusbridge.enums.PostStatus;

import com.campusbridge.file.FileContent;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface PostService {
    PostView createPost(Long userId, CreatePostRequest request);

    PostView createPost(Long userId, CreatePostRequest request, List<MultipartFile> files);

    FileContent readImage(Long postId, Long fileId, Long currentUserId);

    PagedResult<PostView> listPosts(
            String keyword, PostCategory category, PostStatus status, Integer page, Integer size);

    PagedResult<MyReplyPostView> listPostsRepliedByUser(
            Long userId, String keyword, PostCategory category, PostStatus status, Integer page, Integer size);

    PostDetailView getPostDetail(Long postId, Long currentUserId);

    PostView updatePost(Long userId, Long postId, UpdatePostRequest request);

    void deletePost(Long userId, Long postId);
}
