package com.campusbridge.core.community.service.impl;

import com.campusbridge.core.community.enums.InteractionTargetType;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.security.CurrentCaller;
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
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.event.ContentReviewWithdrawn;
import com.campusbridge.core.common.spi.ContentTarget;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.file.dto.view.FileContent;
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
    private static final int MAX_ATTACHMENT_COUNT = 9;

    private final PostMapper postMapper;
    private final ReplyMapper replyMapper;
    private final PostInteractionMapper postInteractionMapper;
    private final FileService fileService;
    private final PostFileMapper postFileMapper;
    private final ContentChecker checker;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(readOnly = true)
    public List<PostView> hotPosts(int limit) {
        return postMapper.selectHotPosts(limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostView> recentPublishedPosts(int limit) {
        return postMapper.selectRecentPublishedPosts(limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostCategory> preferredCategories(long userId, int limit) {
        return postInteractionMapper.selectPreferredPostCategories(userId, limit);
    }

    @Override
    public PostView createPost(Long userId, CreatePostRequest request) {
        return createPost(userId, request, List.of());
    }

    @Override
    public PostView createPost(Long userId, CreatePostRequest request, List<MultipartFile> files) {
        if (files.size() > MAX_ATTACHMENT_COUNT) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "最多提交 9 张图片");
        }
        var check = check(request.title(), request.content());

        Post post = new Post();
        post.setAuthorId(userId);
        post.setCategory(request.category());
        post.setTitle(request.title());
        post.setContent(request.content());
        post.setStatus(check.verdict() == ContentChecker.Verdict.REVIEW
                ? PostStatus.PENDING_REVIEW : PostStatus.PUBLISHED);
        post.setReplyCount(0);
        post.setLikeCount(0);
        post.setMarkCount(0);

        if (postMapper.insert(post) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "Failed to create post");
        }
        for (int i = 0; i < files.size(); i++) {
            Long fileId = fileService.save(userId, FilePurpose.POST, files.get(i)).getId();
            if (postFileMapper.insert(post.getId(), fileId, i) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "Failed to save post image reference");
            }
        }
        requestReview(post, check);
        return PostView.from(post);
    }

    @Override
    public PagedResult<PostView> listPosts(
            String keyword, PostCategory category, PostStatus status, int page, int size) {
        Page<PostView> result = postMapper.selectWithFilters(new Page<>(page, size), category, status, keyword);
        return new PagedResult<>(result.getRecords(), page, size, result.getTotal());
    }

    @Override
    public PagedResult<MyReplyPostView> listPostsRepliedByUser(
            Long userId, String keyword, PostCategory category, PostStatus status, int page, int size) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }

        Page<PostView> result = postMapper.selectRepliedByUser(
                new Page<>(page, size), userId, category, status, keyword);
        List<PostView> posts = result.getRecords();
        if (posts.isEmpty()) {
            return new PagedResult<>(Collections.emptyList(), page, size, result.getTotal());
        }

        List<Long> postIds = posts.stream().map(PostView::id).toList();
        Map<Long, List<ReplyView>> repliesByPostId = replyMapper.selectByAuthorAndPostIds(userId, postIds)
                .stream()
                .collect(Collectors.groupingBy(ReplyView::postId));

        List<MyReplyPostView> items = posts.stream()
                .map(post -> {
                    List<ReplyView> replies = repliesByPostId.getOrDefault(post.id(), Collections.emptyList());
                    LocalDateTime lastReplyAt = replies.stream()
                            .map(ReplyView::createdAt)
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
        return new PagedResult<>(items, page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public PostDetailView getPostDetail(Long postId, Long currentUserId) {
        return detail(postId, currentUserId, false);
    }

    @Override
    @Transactional(readOnly = true)
    public PostDetailView getAdminDetail(Long postId, Long adminId) {
        return detail(postId, adminId, true);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<ReplyView> listReplies(long postId, Long currentUserId, int page, int size) {
        requireReadablePost(postId, currentUserId, false);
        var result = replyMapper.selectByPostId(Page.of(page, size), postId);
        return new PagedResult<>(result.getRecords(), page, size, result.getTotal());
    }

    private PostView requireReadablePost(long postId, Long currentUserId, boolean archive) {
        PostView post = postMapper.selectDetailById(postId);
        if (post == null || !readable(post.status(), post.authorId(), currentUserId, archive)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    private PostDetailView detail(long postId, Long currentUserId, boolean archive) {
        var post = requireReadablePost(postId, currentUserId, archive);
        var accepted = post.acceptedReplyId() == null
                ? null : replyMapper.selectPublishedReply(postId, post.acceptedReplyId());
        List<ReplyView> replies = replyMapper.selectByPostId(Page.of(1, 50, false), postId).getRecords();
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
                post.acceptedReplyId(), accepted, postFileMapper.selectFileIds(postId).stream()
                        .map(id -> fileService.view(id, imageUrl(postId, id))).toList());
    }

    @Override
    public PostView updatePost(Long userId, Long postId, UpdatePostRequest request) {
        Post post = ownPost(userId, postId);
        PostStatus expectedStatus = post.getStatus();
        if (!expectedStatus.isEditableByAuthor()) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "当前状态不能编辑帖子");
        }
        var check = check(request.title(), request.content());
        PostStatus next = expectedStatus == PostStatus.REJECTED ? PostStatus.PUBLISHED : expectedStatus;
        if (check.verdict() == ContentChecker.Verdict.REVIEW) {
            next = PostStatus.PENDING_REVIEW;
        }
        post.setTitle(request.title());
        post.setContent(request.content());
        post.setStatus(next);
        post.setUpdatedAt(LocalDateTime.now());

        if (postMapper.updateContent(post, expectedStatus) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT,
                    "Post status changed before update");
        }
        requestReview(post, check);
        return postMapper.selectDetailById(postId);
    }

    @Override
    public PostView closePost(Long userId, Long postId) {
        return changeStatus(userId, postId, PostStatus.PUBLISHED, PostStatus.CLOSED);
    }

    @Override
    public PostView reopenPost(Long userId, Long postId) {
        return changeStatus(userId, postId, PostStatus.CLOSED, PostStatus.PUBLISHED);
    }

    private PostView changeStatus(long userId, long postId, PostStatus expected, PostStatus next) {
        Post post = ownPost(userId, postId);
        if (post.getStatus() != expected || postMapper.transition(postId, expected, next) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "当前状态不能切换帖子状态");
        }
        return postMapper.selectDetailById(postId);
    }

    @Override
    public void deletePost(Long userId, Long postId) {
        Post post = ownPost(userId, postId);
        if (postMapper.markDeletedById(postId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        if (post.getStatus() == PostStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.POST, postId, userId));
        }
    }

    @Override
    public FileContent readImage(Long postId, Long fileId, Long currentUserId) {
        Post post = postMapper.selectById(postId);
        if (post == null || !readable(post.getStatus(), post.getAuthorId(), currentUserId, true)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        if (!postFileMapper.selectFileIds(postId).contains(fileId)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return fileService.read(fileId);
    }

    private String imageUrl(Long postId, Long fileId) {
        return "/api/v1/posts/" + postId + "/images/" + fileId;
    }

    private boolean readable(PostStatus status, long author, Long viewer, boolean archive) {
        if (status.isPubliclyVisible()) {
            return true;
        }
        if (viewer == null || (status == PostStatus.DELETED && !archive)) {
            return false;
        }
        return (viewer == author && status != PostStatus.DELETED) || CurrentCaller.isAdmin(viewer);
    }

    private Post ownPost(long userId, long postId) {
        Post post = postMapper.lock(postId);
        if (post == null || post.getStatus() == PostStatus.DELETED) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        if (post.getAuthorId() != userId) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return post;
    }

    private ContentChecker.Result check(String title, String content) {
        var result = checker.check(ContentChecker.Mode.MODERATED, title, content);
        if (result.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, result.reason());
        }
        return result;
    }

    private void requestReview(Post post, ContentChecker.Result check) {
        if (check.verdict() == ContentChecker.Verdict.REVIEW) {
            events.publishEvent(new ContentReviewRequested(ContentTarget.POST, post.getId(), post.getAuthorId(),
                    Map.of("title", post.getTitle(), "content", post.getContent()),
                    postFileMapper.selectFileIds(post.getId()), check.reason()));
        }
    }
}
