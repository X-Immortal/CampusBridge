package com.campusbridge.core.community;

import com.campusbridge.core.community.enums.ReplyStatus;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.entity.PostInteraction;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.mapper.PostInteractionMapper;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.community.mapper.ReplyMapper;
import org.springframework.context.ApplicationEventPublisher;
import com.campusbridge.core.community.service.impl.ReplyNotificationServiceImpl;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.community.service.impl.InteractionServiceImpl;
import com.campusbridge.core.community.service.impl.PostServiceImpl;
import com.campusbridge.core.community.service.impl.ReplyServiceImpl;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.community.mapper.PostFileMapper;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
                posts, replies, interactions, files, postFiles, new ContentChecker(),
                mock(ApplicationEventPublisher.class));
        replyService = new ReplyServiceImpl(replies, posts,
                new ReplyNotificationServiceImpl(mock(ApplicationEventPublisher.class)), new ContentChecker());
        interactionService = new InteractionServiceImpl(interactions, posts, replies,
                mock(ApplicationEventPublisher.class));
    }

    @Test
    void editingCannotBypassPublishModeration() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED));
        UpdatePostRequest request = new UpdatePostRequest("Updated title", "Updated content", null);
        request.setContent("代考");
        assertThatThrownBy(() -> service.updatePost(1L, 10L, request)).isInstanceOf(BusinessException.class);
        verify(posts, never()).updateContent(any(), any());
    }

    @Test
    void authorCannotPublishModeratedPostOrSetReportStatus() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.HIDDEN), post(PostStatus.PUBLISHED));
        UpdatePostRequest request = new UpdatePostRequest("Updated title", "Updated content", null);
        request.setStatus(PostStatus.PUBLISHED);
        assertThatThrownBy(() -> service.updatePost(1L, 10L, request)).isInstanceOf(BusinessException.class);
        request.setStatus(PostStatus.HIDDEN);
        assertThatThrownBy(() -> service.updatePost(1L, 10L, request)).isInstanceOf(BusinessException.class);
        verify(posts, never()).updateContent(any(), any());
    }

    @Test
    void anonymousOrOtherUserCannotReadHiddenPost() {
        when(posts.selectDetailById(10L)).thenReturn(PostView.from(post(PostStatus.HIDDEN)));
        assertThatThrownBy(() -> service.getPostDetail(10L, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.getPostDetail(10L, 2L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void ownerCanReadHiddenPost() {
        when(posts.selectDetailById(10L)).thenReturn(PostView.from(post(PostStatus.HIDDEN)));
        assertThat(service.getPostDetail(10L, 1L).getPost().getId()).isEqualTo(10L);
    }

    @Test
    void deletedPostIsNotReadableEvenByAuthor() {
        when(posts.selectDetailById(10L)).thenReturn(PostView.from(post(PostStatus.DELETED)));
        assertThatThrownBy(() -> service.getPostDetail(10L, 1L)).isInstanceOf(BusinessException.class);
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
        when(replies.insert(any(Reply.class))).thenReturn(1);
        when(posts.incrementReplyCount(10L)).thenReturn(1);
        CreateReplyRequest request = new CreateReplyRequest();
        request.setContent("Reply");
        replyService.createReply(2L, 10L, request);
        verify(posts).incrementReplyCount(10L);
        verify(posts, never()).updateById(any(Post.class));
        assertThatThrownBy(() -> replyService.createReply(2L, 10L, request)).isInstanceOf(BusinessException.class);
    }

    @Test
    void acceptingReplyDoesNotInsertUnsupportedInteractionType() {
        when(posts.lock(10L)).thenReturn(post(PostStatus.PUBLISHED));
        Reply reply = new Reply();
        reply.setId(20L);
        reply.setPostId(10L);
        reply.setStatus(ReplyStatus.PUBLISHED);
        reply.setAuthorId(2L);
        when(replies.selectById(20L)).thenReturn(reply);
        when(posts.updateAcceptedReply(10L, 20L)).thenReturn(1);

        var result = interactionService.acceptReply(1L, 10L, 20L);
        assertThat(result.postId()).isEqualTo(10L);
        assertThat(result.acceptedReplyId()).isEqualTo(20L);

        verify(posts).updateAcceptedReply(10L, 20L);
        verify(interactions, never()).insert(any(PostInteraction.class));
    }

    private Post post(PostStatus status) {
        Post post = new Post();
        post.setId(10L);
        post.setAuthorId(1L);
        post.setTitle("Question");
        post.setContent("Details");
        post.setCategory(PostCategory.INQUIRY_HELP);
        post.setStatus(status);
        return post;
    }

    private CreatePostRequest request() {
        CreatePostRequest request = new CreatePostRequest();
        request.setCategory(PostCategory.INQUIRY_HELP);
        request.setTitle("Question");
        request.setContent("Details");
        return request;
    }
}
