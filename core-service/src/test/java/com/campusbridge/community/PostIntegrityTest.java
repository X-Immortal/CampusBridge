package com.campusbridge.community;

import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.entity.PostInteraction;
import com.campusbridge.community.entity.Reply;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.community.mapper.PostFileMapper;
import com.campusbridge.community.mapper.PostInteractionMapper;
import com.campusbridge.community.mapper.PostMapper;
import com.campusbridge.community.mapper.PostTagMapper;
import com.campusbridge.community.mapper.ReplyMapper;
import com.campusbridge.community.service.impl.InteractionServiceImpl;
import com.campusbridge.community.service.impl.PostServiceImpl;
import com.campusbridge.community.service.impl.ReplyServiceImpl;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.file.service.FileService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> service.updatePost(1L, 10L, request));
        verify(posts, never()).updateContent(any(), any());
    }

    @Test
    void createRejectsContactTagsBeforeWritingPostOrImages() {
        var request = new CreatePostRequest("Title", "Details", List.of("微 信"));
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> service.createPost(1L, request));
        verify(posts, never()).insert(any(Post.class));
        verify(files, never()).save(anyLong(), any(), any());
    }

    @Test
    void statusCommandsRejectModeratedPosts() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.HIDDEN), post(PostStatus.PENDING_REVIEW));
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> service.reopenPost(1L, 10L));
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> service.closePost(1L, 10L));
        verify(posts, never()).transition(anyLong(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({"HIDDEN,", "HIDDEN,2", "DELETED,1"})
    void unavailablePostIsNotDisclosedToTheViewer(PostStatus status, Long viewer) {
        when(posts.selectDetailById(10L)).thenReturn(view(status));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.detail(10L, viewer, false));
    }

    @Test
    void ownerCanReadHiddenPost() {
        when(posts.selectDetailById(10L)).thenReturn(view(PostStatus.HIDDEN));
        assertThat(service.detail(10L, 1L, false).post().id()).isEqualTo(10L);
        verify(replies, never()).selectRoots(any(), anyLong(), any());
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
        when(posts.selectImageOwner(10L, 3L)).thenReturn(post(PostStatus.HIDDEN));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.readImage(10L, 3L, 2L));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.readImage(10L, 4L, null));
        verify(files, never()).read(any());
    }

    @Test
    void replyIsInsertedOnlyWhenTheAtomicCountUpdateSucceeds() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED));
        when(replies.insert(any(Reply.class))).thenAnswer(invocation -> {
            invocation.<Reply>getArgument(0).setId(20L);
            return 1;
        });
        when(posts.incrementReplyCount(10L)).thenReturn(1, 0);
        var request = new CreateReplyRequest(null, "Reply");
        replyService.createReply(2L, 10L, request);
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> replyService.createReply(2L, 10L, request));
        verify(posts, times(2)).incrementReplyCount(10L);
        verify(posts, never()).updateById(any(Post.class));
        verify(replies).insert(any(Reply.class));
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
                0, 0, 0, null, null, 0, null, null, null, null);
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
