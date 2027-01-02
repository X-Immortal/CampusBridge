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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
        when(posts.lock(uid(10))).thenReturn(post(PostStatus.PUBLISHED));
        UpdatePostRequest request = new UpdatePostRequest("Updated title", "Details", List.of("代考"), null);
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> service.updatePost(uid(1), uid(10), request));
        verify(posts, never()).updateContent(any(), any());
    }

    @Test
    void createRejectsContactTagsBeforeWritingPostOrImages() {
        var request = new CreatePostRequest("Title", "Details", List.of("微 信"));
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> service.createPost(uid(1), request));
        verify(posts, never()).insert(any(Post.class));
        verify(files, never()).save(any(UUID.class), any(), any());
    }

    @Test
    void statusCommandsRejectModeratedPosts() {
        when(posts.lock(uid(10))).thenReturn(post(PostStatus.HIDDEN), post(PostStatus.PENDING_REVIEW));
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> service.reopenPost(uid(1), uid(10)));
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> service.closePost(uid(1), uid(10)));
        verify(posts, never()).transition(any(UUID.class), any(), any());
    }

    @ParameterizedTest
    @CsvSource({"HIDDEN,", "HIDDEN,01950000-0000-7000-8000-000000000002",
            "DELETED,01950000-0000-7000-8000-000000000001"})
    void unavailablePostIsNotDisclosedToTheViewer(PostStatus status, UUID viewer) {
        when(posts.selectDetailById(uid(10))).thenReturn(view(status));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.detail(uid(10), viewer, false));
    }

    @Test
    void ownerCanReadHiddenPost() {
        when(posts.selectDetailById(uid(10))).thenReturn(view(PostStatus.HIDDEN));
        assertThat(service.detail(uid(10), uid(1), false).post().id()).isEqualTo(uid(10));
        verify(replies, never()).selectRoots(any(), any(UUID.class), any());
    }

    @Test
    void postImagesAreSavedAndReferencedInSelectionOrder() {
        StoredFile stored = mock(StoredFile.class);
        when(stored.getId()).thenReturn(uid(3));
        MockMultipartFile image = new MockMultipartFile("files", "picture.png", "image/png", new byte[]{1});
        when(files.save(uid(1), FilePurpose.POST, image)).thenReturn(stored);
        when(postFiles.insert(uid(10), uid(3), 0)).thenReturn(1);
        when(posts.insert(any(Post.class))).thenAnswer(invocation -> {
            ((Post) invocation.getArgument(0)).setId(uid(10));
            return 1;
        });

        service.createPost(uid(1), request(), List.of(image));

        verify(postFiles).insert(uid(10), uid(3), 0);
    }

    @Test
    void postDetailLoadsImageMetadataInBatchAndKeepsSelectionOrder() {
        var first = new StoredFile();
        first.setId(uid(4));
        var second = new StoredFile();
        second.setId(uid(3));
        var fileIds = List.of(uid(4), uid(3));
        when(posts.selectDetailById(uid(10))).thenReturn(view(PostStatus.PUBLISHED));
        when(postFiles.selectFileIds(uid(10))).thenReturn(fileIds);
        when(files.metadataByIds(fileIds)).thenReturn(Map.of(uid(3), second, uid(4), first));

        assertThat(service.detail(uid(10), null, false).images()).extracting(FileView::fileUrl)
                .containsExactly("/api/v1/posts/" + uid(10) + "/images/" + uid(4), "/api/v1/posts/" + uid(10)
                        + "/images/" + uid(3));
        verify(files).metadataByIds(fileIds);
    }

    @Test
    void imageReadRechecksVisibilityAndPostAssociation() {
        when(posts.selectImageOwner(uid(10), uid(3))).thenReturn(post(PostStatus.HIDDEN));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.readImage(uid(10), uid(3), uid(2)));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> service.readImage(uid(10), uid(4), null));
        verify(files, never()).read(any());
    }

    @Test
    void replyIsInsertedOnlyWhenTheAtomicCountUpdateSucceeds() {
        when(posts.lock(uid(10))).thenReturn(post(PostStatus.PUBLISHED));
        when(replies.insert(any(Reply.class))).thenAnswer(invocation -> {
            invocation.<Reply>getArgument(0).setId(uid(20));
            return 1;
        });
        when(posts.incrementReplyCount(uid(10))).thenReturn(1, 0);
        var request = new CreateReplyRequest(null, "Reply");
        replyService.createReply(uid(2), uid(10), request);
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> replyService.createReply(uid(2), uid(10), request));
        verify(posts, times(2)).incrementReplyCount(uid(10));
        verify(posts, never()).updateById(any(Post.class));
        verify(replies).insert(any(Reply.class));
    }

    @Test
    void pinningReplyDoesNotCreateAReaction() {
        when(posts.lock(uid(10))).thenReturn(post(PostStatus.PUBLISHED));
        Reply reply = new Reply();
        reply.setId(uid(20));
        reply.setPostId(uid(10));
        reply.setStatus(ReplyStatus.PUBLISHED);
        reply.setAuthorId(uid(2));
        when(replies.lock(uid(20))).thenReturn(reply);
        when(posts.updatePinnedReply(uid(10), uid(20))).thenReturn(1);

        var result = interactionService.pinReply(uid(1), uid(10), uid(20));
        assertThat(result.postId()).isEqualTo(uid(10));
        assertThat(result.pinnedReplyId()).isEqualTo(uid(20));

        verify(posts).updatePinnedReply(uid(10), uid(20));
        verify(interactions, never()).insert(any(PostInteraction.class));
    }

    private PostView.Row view(PostStatus status) {
        return new PostView.Row(uid(10), uid(1), null, null, List.of(), "Question", "Details", status,
                0, 0, 0, null, null, 0, null, null, null, null);
    }

    private Post post(PostStatus status) {
        Post post = new Post();
        post.setId(uid(10));
        post.setAuthorId(uid(1));
        post.setTitle("Question");
        post.setContent("Details");
        post.setStatus(status);
        return post;
    }

    private CreatePostRequest request() {
        return new CreatePostRequest("Question", "Details", List.of());
    }
}
