package com.campusbridge.core.community.service.impl;

import com.campusbridge.core.community.enums.InteractionTargetType;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.dto.view.MyReplyPostView;
import com.campusbridge.core.community.dto.view.PostDetailView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.PostInteraction;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostInteractionType;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostInteractionMapper;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import com.campusbridge.core.moderation.service.ContentModerationService;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.community.mapper.PostFileMapper;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Transactional
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final int MAX_ATTACHMENT_COUNT = 9;

    private final PostMapper postMapper;
    private final ReplyMapper replyMapper;
    private final PostInteractionMapper postInteractionMapper;
    private final FileService fileService;
    private final PostFileMapper postFileMapper;
    private final ContentModerationService contentModerationService;

    @Override
    public PostView createPost(Long userId, CreatePostRequest request) {
        return createPost(userId, request, List.of());
    }

    @Override
    public PostView createPost(Long userId, CreatePostRequest request, List<MultipartFile> files) {
        if (files.size() > MAX_ATTACHMENT_COUNT) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "最多提交 9 张图片");
        }
        contentModerationService.assertPostPublishAllowed(userId, request);

        LocalDateTime now = LocalDateTime.now();
        Post post = new Post();
        post.setAuthorId(userId);
        post.setCategory(request.getCategory());
        post.setTitle(request.getTitle());
        post.setContent(request.getContent());
        post.setStatus(PostStatus.PUBLISHED);
        post.setReplyCount(0);
        post.setLikeCount(0);
        post.setMarkCount(0);
        post.setCreatedAt(now);
        post.setUpdatedAt(now);

        if (postMapper.insert(post) != 1) {
            throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR,
                    "Failed to create post");
        }
        for (int i = 0; i < files.size(); i++) {
            Long fileId = fileService.save(userId, FilePurpose.POST, files.get(i)).getId();
            if (postFileMapper.insert(post.getId(), fileId, i) != 1) {
                throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "Failed to save post image reference");
            }
        }
        return PostView.from(post);
    }

    @Override
    public PagedResult<PostView> listPosts(
            String keyword, PostCategory category, PostStatus status, Integer page, Integer size) {
        int safePage = page == null || page < 1 ? DEFAULT_PAGE : page;
        int safeSize = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);

        Page<PostView> result = postMapper.selectWithFilters(new Page<>(safePage, safeSize), category, status, keyword);
        return new PagedResult<>(result.getRecords(), safePage, safeSize, result.getTotal());
    }

    @Override
    public PagedResult<MyReplyPostView> listPostsRepliedByUser(
            Long userId, String keyword, PostCategory category, PostStatus status, Integer page, Integer size) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.AUTH_001_UNAUTHORIZED);
        }

        int safePage = page == null || page < 1 ? DEFAULT_PAGE : page;
        int safeSize = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);

        Page<PostView> result = postMapper.selectRepliedByUser(
                new Page<>(safePage, safeSize), userId, category, status, keyword);
        List<PostView> posts = result.getRecords();
        if (posts.isEmpty()) {
            return new PagedResult<>(Collections.emptyList(), safePage, safeSize, result.getTotal());
        }

        List<Long> postIds = posts.stream().map(PostView::getId).toList();
        Map<Long, List<ReplyView>> repliesByPostId = replyMapper.selectByAuthorAndPostIds(userId, postIds)
                .stream()
                .collect(Collectors.groupingBy(ReplyView::getPostId));

        List<MyReplyPostView> items = posts.stream()
                .map(post -> {
                    List<ReplyView> replies = repliesByPostId.getOrDefault(post.getId(), Collections.emptyList());
                    LocalDateTime lastReplyAt = replies.stream()
                            .map(ReplyView::getCreatedAt)
                            .filter(value -> value != null)
                            .max(LocalDateTime::compareTo)
                            .orElse(null);
                    return new MyReplyPostView(
                            post,
                            replies,
                            lastReplyAt,
                            (long) replies.size());
                })
                .toList();
        return new PagedResult<>(items, safePage, safeSize, result.getTotal());
    }

    @Override
    public PostDetailView getPostDetail(Long postId, Long currentUserId) {
        PostView post = postMapper.selectDetailById(postId);
        if (post == null || post.getStatus() == PostStatus.DELETED) {
            throw new BusinessException(ErrorCode.POST_001_NOT_FOUND);
        }
        if ((post.getStatus() != PostStatus.PUBLISHED && post.getStatus() != PostStatus.CLOSED)
                && !post.getAuthorId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.POST_001_NOT_FOUND);
        }
        List<ReplyView> replies = replyMapper.selectByPostId(postId, 0, 50);
        boolean likedByCurrentUser = false;
        boolean markedByCurrentUser = false;
        if (currentUserId != null) {
            PostInteraction likeInteraction = postInteractionMapper.selectByUserTargetType(
                    currentUserId, InteractionTargetType.POST, postId, PostInteractionType.LIKE);
            likedByCurrentUser = likeInteraction != null;
            PostInteraction markInteraction = postInteractionMapper.selectByUserTargetType(
                    currentUserId, InteractionTargetType.POST, postId, PostInteractionType.MARK);
            markedByCurrentUser = markInteraction != null;
        }
        return new PostDetailView(
                post, replies, likedByCurrentUser, markedByCurrentUser,
                post.getAcceptedReplyId(), postFileMapper.selectFileIds(postId).stream()
                        .map(id -> fileService.view(id, imageUrl(postId, id))).toList());
    }

    @Override
    public PostView updatePost(Long userId, Long postId, UpdatePostRequest request) {
        Post post = requirePostExists(postId);
        if (!userId.equals(post.getAuthorId())) {
            throw new BusinessException(ErrorCode.POST_002_PERMISSION_DENIED);
        }

        PostStatus expectedStatus = post.getStatus();
        post.setTitle(request.getTitle());
        post.setContent(request.getContent());
        if (request.getStatus() != null) {
            boolean editableStatus = expectedStatus == PostStatus.DRAFT
                    || expectedStatus == PostStatus.PUBLISHED || expectedStatus == PostStatus.CLOSED;
            boolean publishOrClose = request.getStatus() == PostStatus.PUBLISHED
                    || request.getStatus() == PostStatus.CLOSED;
            if (!editableStatus || !publishOrClose) {
                throw new BusinessException(ErrorCode.POST_002_PERMISSION_DENIED,
                        "Only an available post or draft can be published or closed by its author");
            }
            post.setStatus(request.getStatus());
        }
        contentModerationService.assertPostUpdateAllowed(userId, request);
        post.setUpdatedAt(LocalDateTime.now());

        if (postMapper.updateContent(post, expectedStatus) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT,
                    "Post status changed before update");
        }
        return postMapper.selectDetailById(postId);
    }

    @Override
    public void deletePost(Long userId, Long postId) {
        Post post = requirePostExists(postId);
        if (!userId.equals(post.getAuthorId())) {
            throw new BusinessException(ErrorCode.POST_002_PERMISSION_DENIED);
        }
        postMapper.markDeletedById(postId);
    }

    @Override
    public FileContent readImage(Long postId, Long fileId, Long currentUserId) {
        Post post = requirePostExists(postId);
        if (post.getStatus() != PostStatus.PUBLISHED && post.getStatus() != PostStatus.CLOSED
                && !post.getAuthorId().equals(currentUserId)) {
            throw new BusinessException(ErrorCode.POST_001_NOT_FOUND);
        }
        if (!postFileMapper.selectFileIds(postId).contains(fileId)) {
            throw new BusinessException(ErrorCode.POST_001_NOT_FOUND);
        }
        return fileService.read(fileId);
    }

    private String imageUrl(Long postId, Long fileId) {
        return "/api/v1/posts/" + postId + "/images/" + fileId;
    }

    private Post requirePostExists(Long postId) {
        Post post = postMapper.selectById(postId);
        if (post == null || post.getStatus() == PostStatus.DELETED) {
            throw new BusinessException(ErrorCode.POST_001_NOT_FOUND);
        }
        return post;
    }
}
