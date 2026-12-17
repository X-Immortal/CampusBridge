package com.campusbridge.community.service.impl;

import com.campusbridge.community.enums.InteractionTargetType;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.security.CurrentCaller;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.dto.view.MyReplyPostView;
import com.campusbridge.community.dto.view.PostDetailView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.dto.view.ReplyLocation;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.entity.PostInteraction;
import com.campusbridge.community.enums.PostInteractionType;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.file.event.PostImagesRemoved;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.PostTagMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.spi.ContentTarget;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.community.service.PostService;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import com.campusbridge.community.mapper.PostFileMapper;
import org.springframework.web.multipart.MultipartFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Transactional
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final int MAX_ATTACHMENT_COUNT = 9;

    private final PostMapper postMapper;
    private final PostTagMapper postTags;
    private final ReplyMapper replyMapper;
    private final PostInteractionMapper postInteractionMapper;
    private final FileService fileService;
    private final PostFileMapper postFileMapper;
    private final ContentChecker checker;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    @Transactional(readOnly = true)
    public List<PostView> hotPosts(int limit) {
        return postMapper.selectHotPosts(limit).stream().map(row -> row.toView(apiPaths)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostView> recentPublishedPosts(int limit) {
        return postMapper.selectRecentPublishedPosts(limit).stream().map(row -> row.toView(apiPaths)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> preferredTags(long userId, int limit) {
        return postInteractionMapper.selectPreferredPostTags(userId, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> recommendedTags() {
        return postTags.selectPopularTags(10);
    }

    @Override
    public PostView createPost(Long userId, CreatePostRequest request) {
        return createPost(userId, request, List.of());
    }

    @Override
    public PostView createPost(Long userId, CreatePostRequest request, List<MultipartFile> files) {
        var tags = normalizeTags(request.tags());
        var check = check(request.title(), request.content(), tags);

        Post post = new Post();
        post.setAuthorId(userId);
        post.setTitle(request.title());
        post.setContent(request.content());
        post.setStatus(check.verdict() == ContentChecker.Verdict.REVIEW
                ? PostStatus.PENDING_REVIEW : PostStatus.PUBLISHED);
        post.setReplyCount(0);
        post.setLikeCount(0);
        post.setMarkCount(0);

        if (postMapper.insert(post) != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,
                    "发帖失败");
        }
        insertTags(post.getId(), tags);
        var fileIds = saveImages(userId, List.of(), files);
        insertImages(post.getId(), fileIds);
        requestReview(post, tags, check, fileIds);
        return findPost(post.getId());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<PostView> listPosts(
            String keyword, String tag, PostStatus status, int page, int size) {
        var result = postMapper.selectWithFilters(
                new Page<>(page, size), normalizeTagFilter(tag), status, keyword);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<PostView> listByAuthor(long authorId, Long viewer, boolean publicOnly,
            String keyword, String tag, PostStatus status, int page, int size) {
        var result = postMapper.selectByAuthor(Page.of(page, size), authorId, viewer, publicOnly,
                normalizeTagFilter(tag), status, keyword);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<MyReplyPostView> listPostsRepliedByUser(
            Long userId, String keyword, String tag, PostStatus status, int page, int size) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }

        var result = postMapper.selectRepliedByUser(
                new Page<>(page, size), userId, normalizeTagFilter(tag), status, keyword);
        var posts = result.getRecords();
        if (posts.isEmpty()) {
            return new PagedResult<>(Collections.emptyList(), page, size, result.getTotal());
        }

        List<Long> postIds = posts.stream().map(PostView.Row::id).toList();
        Map<Long, List<ReplyView>> repliesByPostId = replyMapper.selectByAuthorAndPostIds(userId, postIds)
                .stream().map(row -> row.toView(apiPaths))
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
                            post.toView(apiPaths),
                            replies,
                            lastReplyAt,
                            (long) replies.size());
                })
                .toList();
        return new PagedResult<>(items, page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public ReplyLocation locateReply(long postId, long replyId) {
        var location = replyMapper.locate(postId, replyId);
        if (location == null) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        return location;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ReplyView> listReplies(long postId, Long currentUserId, int page, int size, boolean archive) {
        requireReadablePost(postId, currentUserId, archive);
        if (archive) {
            var result = replyMapper.selectArchive(Page.of(page, size), postId, currentUserId);
            return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                    page, size, result.getTotal());
        }

        var result = replyMapper.selectRoots(Page.of(page, size), postId, currentUserId);
        if (result.getRecords().isEmpty()) {
            return new PagedResult<>(List.of(), page, size, result.getTotal());
        }
        var rootIds = result.getRecords().stream().map(ReplyView.Row::id).toList();
        var previews = replyMapper.selectChildPreviews(postId, rootIds, currentUserId).stream()
                .map(row -> row.toView(apiPaths))
                .collect(Collectors.groupingBy(ReplyView::rootReplyId));
        var counts = replyMapper.selectChildCounts(postId, rootIds).stream()
                .collect(Collectors.toMap(ReplyMapper.ChildCount::rootReplyId, ReplyMapper.ChildCount::childCount));
        var roots = result.getRecords().stream().map(root -> root.toView(apiPaths,
                counts.getOrDefault(root.id(), 0L), previews.getOrDefault(root.id(), List.of()))).toList();
        return new PagedResult<>(roots, page, size, result.getTotal());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<ReplyView> listChildren(long postId, long rootId, Long viewer, int page, int size) {
        requireReadablePost(postId, viewer, false);
        var root = replyMapper.selectById(rootId);
        if (root == null || root.getPostId() != postId
                || root.getRootReplyId() != null || root.getStatus() != ReplyStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.REPLY_NOT_FOUND);
        }
        var result = replyMapper.selectChildren(Page.of(page, size), postId, rootId, viewer);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    private PostView findPost(long postId) {
        var row = postMapper.selectDetailById(postId);
        return row == null ? null : row.toView(apiPaths);
    }

    private PostView requireReadablePost(long postId, Long currentUserId, boolean archive) {
        PostView post = findPost(postId);
        if (post == null || !readable(post.status(), post.authorId(), currentUserId, archive)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PostDetailView detail(long postId, Long currentUserId, boolean archive) {
        var post = requireReadablePost(postId, currentUserId, archive);
        var pinned = post.pinnedReplyId() == null
                ? null : replyMapper.selectReply(postId, post.pinnedReplyId(), currentUserId);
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
        var fileIds = postFileMapper.selectFileIds(postId);
        var metadata = fileService.metadataByIds(fileIds);
        var images = fileIds.stream()
                .map(id -> FileView.from(metadata.get(id), apiPaths.postImage(postId, id))).toList();
        return new PostDetailView(post, likedByCurrentUser, markedByCurrentUser,
                pinned == null ? null : pinned.id(), pinned == null ? null : pinned.toView(apiPaths), images);
    }

    @Override
    public PostView updatePost(Long userId, Long postId, UpdatePostRequest request) {
        return updatePost(userId, postId, request, null);
    }

    @Override
    public PostView updatePost(Long userId, Long postId, UpdatePostRequest request, List<MultipartFile> files) {
        Post post = ownPost(userId, postId);
        PostStatus expectedStatus = post.getStatus();
        if (!expectedStatus.isEditableByAuthor()) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "当前状态不能编辑帖子");
        }
        var tags = normalizeTags(request.tags());
        var check = check(request.title(), request.content(), tags);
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
        postTags.deleteByPostId(postId);
        insertTags(postId, tags);
        if (request.keepFileIds() != null || files != null) {
            replaceImages(userId, postId, request.keepFileIds(),
                    files == null ? List.of() : files);
        }
        if (check.verdict() == ContentChecker.Verdict.REVIEW) {
            requestReview(post, tags, check, postFileMapper.selectFileIds(postId));
        }
        return findPost(postId);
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
        return findPost(postId);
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
        if (postFileMapper.countByPostIdAndFileId(postId, fileId) == 0) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return fileService.read(fileId);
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

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        if (tags.size() > 5) {
            throw new FieldValidationException("tags", "最多提交 5 个话题标签");
        }
        var normalized = new TreeSet<String>();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                throw new FieldValidationException("tags", "话题标签不能为空");
            }
            String text = tag.strip();
            if (text.codePointCount(0, text.length()) > 20) {
                throw new FieldValidationException("tags", "每个话题标签最多 20 字");
            }
            normalized.add(text);
        }
        return List.copyOf(normalized);
    }

    private String normalizeTagFilter(String tag) {
        return tag == null || tag.isBlank() ? null : tag.strip();
    }

    private void insertTags(long postId, List<String> tags) {
        for (int slot = 0; slot < tags.size(); slot++) {
            if (postTags.insert(postId, tags.get(slot), slot) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "保存帖子话题标签失败");
            }
        }
    }

    private ContentChecker.Result check(String title, String content, List<String> tags) {
        var fields = new ArrayList<String>(List.of(title, content));
        fields.addAll(tags);
        var result = checker.check(ContentChecker.Mode.MODERATED, fields.toArray(String[]::new));
        if (result.verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_BLOCKED, result.reason());
        }
        return result;
    }

    private void replaceImages(long userId, long postId, List<Long> keepFileIds, List<MultipartFile> files) {
        List<Long> previous = postFileMapper.selectFileIds(postId);
        List<Long> keep = keepFileIds == null ? previous : keepFileIds;
        if (new HashSet<>(keep).size() != keep.size() || !previous.containsAll(keep)) {
            throw new FieldValidationException("keepFileIds", "只能保留本帖已有且不重复的图片");
        }
        if (keep.size() + files.size() > MAX_ATTACHMENT_COUNT) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "最多提交 9 张图片");
        }
        var next = saveImages(userId, keep, files);
        if (!next.equals(previous)) {
            postFileMapper.deleteByPostId(postId);
            insertImages(postId, next);
            var removed = previous.stream().filter(id -> !keep.contains(id)).toList();
            if (!removed.isEmpty()) {
                events.publishEvent(new PostImagesRemoved(removed));
            }
        }
    }

    private List<Long> saveImages(long userId, List<Long> keep, List<MultipartFile> files) {
        List<Long> ids = new ArrayList<>(keep);
        for (var upload : files) {
            ids.add(fileService.save(userId, FilePurpose.POST, upload).getId());
        }
        return ids;
    }

    private void insertImages(long postId, List<Long> ids) {
        for (int i = 0; i < ids.size(); i++) {
            if (postFileMapper.insert(postId, ids.get(i), i) != 1) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "保存帖子图片失败");
            }
        }
    }

    private void requestReview(Post post, List<String> tags, ContentChecker.Result check, List<Long> fileIds) {
        if (check.verdict() == ContentChecker.Verdict.REVIEW) {
            events.publishEvent(new ContentReviewRequested(ContentTarget.POST, post.getId(), post.getAuthorId(),
                    Map.of("title", post.getTitle(), "content", post.getContent(), "tags", tags),
                    fileIds, check.reason()));
        }
    }
}
