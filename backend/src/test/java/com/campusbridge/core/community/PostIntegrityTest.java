package com.campusbridge.core.community;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.FieldValidationException;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.PostInteraction;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostInteractionMapper;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.PostTagMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.community.service.impl.InteractionServiceImpl;
import com.campusbridge.core.community.service.impl.PostServiceImpl;
import com.campusbridge.core.community.service.impl.ReplyServiceImpl;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.community.mapper.PostFileMapper;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PostIntegrityTest {
    private PostMapper posts;
    private ReplyMapper replies;
    private PostInteractionMapper interactions;
    private FileService files;
    private PostFileMapper postFiles;
    private PostServiceImpl service;
    private ReplyServiceImpl replyService;
    private InteractionServiceImpl interactionService;

    @BeforeEach
    void setUp() {
        posts = mock(PostMapper.class);
        replies = mock(ReplyMapper.class);
        interactions = mock(PostInteractionMapper.class);
        files = mock(FileService.class);
        postFiles = mock(PostFileMapper.class);
        service = new PostServiceImpl(
                posts, mock(PostTagMapper.class), replies, interactions, files, postFiles, new ContentChecker(),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        replyService = new ReplyServiceImpl(replies, posts,
                mock(ApplicationEventPublisher.class), new ContentChecker(), new ApiPaths("/api/v1"));
        interactionService = new InteractionServiceImpl(interactions, posts, replies,
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
    }

    @Test
    void editingCannotBypassPublishModeration() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED));
        UpdatePostRequest request = new UpdatePostRequest("Updated title", "Details", List.of("代考"), null);
        assertThatThrownBy(() -> service.updatePost(1L, 10L, request)).isInstanceOf(BusinessException.class);
        verify(posts, never()).updateContent(any(), any());
    }

    @Test
    void createRejectsContactTagsBeforeWritingPostOrImages() {
        var request = new CreatePostRequest("Title", "Details", List.of("微 信"));
        assertThatThrownBy(() -> service.createPost(1L, request)).isInstanceOfSatisfying(
                BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTENT_BLOCKED));
        verify(posts, never()).insert(any(Post.class));
        verify(files, never()).save(anyLong(), any(), any());
    }

    @Test
    void tagLengthIsCheckedAfterTrimming() {
        var request = new CreatePostRequest("Title", "Details", List.of(" " + "字".repeat(21) + " "));
        assertThatThrownBy(() -> service.createPost(1L, request)).isInstanceOfSatisfying(
                FieldValidationException.class, error -> assertThat(error.getField()).isEqualTo("tags"));
        verify(posts, never()).insert(any(Post.class));
    }

    @Test
    void statusCommandsRejectModeratedPosts() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.HIDDEN), post(PostStatus.PENDING_REVIEW));
        assertThatThrownBy(() -> service.reopenPost(1L, 10L)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.closePost(1L, 10L)).isInstanceOf(BusinessException.class);
        verify(posts, never()).transition(anyLong(), any(), any());
    }

    @Test
    void anonymousOrOtherUserCannotReadHiddenPost() {
        when(posts.selectDetailById(10L)).thenReturn(view(PostStatus.HIDDEN));
        assertThatThrownBy(() -> service.detail(10L, null, false)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.detail(10L, 2L, false)).isInstanceOf(BusinessException.class);
    }

    @Test
    void ownerCanReadHiddenPost() {
        when(posts.selectDetailById(10L)).thenReturn(view(PostStatus.HIDDEN));
        assertThat(service.detail(10L, 1L, false).post().id()).isEqualTo(10L);
        verify(replies, never()).selectRoots(any(), anyLong(), any());
    }

    @Test
    void deletedPostIsNotReadableEvenByAuthor() {
        when(posts.selectDetailById(10L)).thenReturn(view(PostStatus.DELETED));
        assertThatThrownBy(() -> service.detail(10L, 1L, false)).isInstanceOf(BusinessException.class);
    }

    @Test
    void postImagesAreSavedAndReferencedInSelectionOrder() {
        StoredFile stored = mock(StoredFile.class);
        when(stored.getId()).thenReturn(3L);
        MockMultipartFile image = new MockMultipartFile("files", "picture.png", "image/png", new byte[]{1});
        when(files.save(1L, FilePurpose.POST, image)).thenReturn(stored);
        when(postFiles.insert(10L, 3L, 0)).thenReturn(1);
        when(posts.insert(any(Post.class))).thenAnswer(invocation -> {
            ((Post) invocation.getArgument(0)).setId(10L);
            return 1;
        });

        service.createPost(1L, request(), List.of(image));

        verify(postFiles).insert(10L, 3L, 0);
    }

    @Test
    void postDetailLoadsImageMetadataInBatchAndKeepsSelectionOrder() {
        var first = new StoredFile();
        first.setId(4L);
        var second = new StoredFile();
        second.setId(3L);
        var fileIds = List.of(4L, 3L);
        when(posts.selectDetailById(10L)).thenReturn(view(PostStatus.PUBLISHED));
        when(postFiles.selectFileIds(10L)).thenReturn(fileIds);
        when(files.metadataByIds(fileIds)).thenReturn(Map.of(3L, second, 4L, first));

        assertThat(service.detail(10L, null, false).images()).extracting(FileView::fileUrl)
                .containsExactly("/api/v1/posts/10/images/4", "/api/v1/posts/10/images/3");
        verify(files).metadataByIds(fileIds);
    }

    @Test
    void imageReadRechecksVisibilityAndPostAssociation() {
        when(posts.selectById(10L)).thenReturn(post(PostStatus.HIDDEN));
        assertThatThrownBy(() -> service.readImage(10L, 3L, 2L)).isInstanceOf(BusinessException.class);
        verify(files, never()).read(any());
        when(posts.selectById(10L)).thenReturn(post(PostStatus.PUBLISHED));
        when(postFiles.selectFileIds(10L)).thenReturn(List.of(4L));
        assertThatThrownBy(() -> service.readImage(10L, 3L, null)).isInstanceOf(BusinessException.class);
        verify(files, never()).read(any());
    }

    @Test
    void replyUsesAtomicCountAndRejectsClosedPosts() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED), post(PostStatus.CLOSED));
        when(replies.insert(any(Reply.class))).thenAnswer(invocation -> {
            invocation.<Reply>getArgument(0).setId(20L);
            return 1;
        });
        when(posts.incrementReplyCount(10L)).thenReturn(1);
        var request = new CreateReplyRequest(null, "Reply");
        replyService.createReply(2L, 10L, request);
        verify(posts).incrementReplyCount(10L);
        verify(posts, never()).updateById(any(Post.class));
        assertThatThrownBy(() -> replyService.createReply(2L, 10L, request)).isInstanceOf(BusinessException.class);
    }

    @Test
    void pinningReplyDoesNotCreateAReaction() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED));
        Reply reply = new Reply();
        reply.setId(20L);
        reply.setPostId(10L);
        reply.setStatus(ReplyStatus.PUBLISHED);
        reply.setAuthorId(2L);
        when(replies.lock(20L)).thenReturn(reply);
        when(posts.updatePinnedReply(10L, 20L)).thenReturn(1);

        var result = interactionService.pinReply(1L, 10L, 20L);
        assertThat(result.postId()).isEqualTo(10L);
        assertThat(result.pinnedReplyId()).isEqualTo(20L);

        verify(posts).updatePinnedReply(10L, 20L);
        verify(interactions, never()).insert(any(PostInteraction.class));
    }

    private PostView.Row view(PostStatus status) {
        return new PostView.Row(10L, 1L, null, null, List.of(), "Question", "Details", status,
                0, 0, 0, null, null, null);
    }

    private Post post(PostStatus status) {
        Post post = new Post();
        post.setId(10L);
        post.setAuthorId(1L);
        post.setTitle("Question");
        post.setContent("Details");
        post.setStatus(status);
        return post;
    }

    private CreatePostRequest request() {
        return new CreatePostRequest("Question", "Details", List.of());
    }
}
