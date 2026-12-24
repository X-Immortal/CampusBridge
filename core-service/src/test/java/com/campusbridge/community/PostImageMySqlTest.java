package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.governance.service.ReviewTicketService;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class PostImageMySqlTest extends CommunityMySqlSupport {
    @Autowired private ReviewTicketService tickets;

    @Test
    void imageRequiresBothCurrentAttachmentAndPostVisibility() {
        long id = posts.createPost(owner, new CreatePostRequest("配图", "课程信息", List.of()),
                List.of(postImage())).id();
        long other = posts.createPost(owner, new CreatePostRequest("其他帖子", "资料", List.of())).id();
        long image = posts.detail(id, null, false).images().get(0).id();
        assertThat(posts.readImage(id, image, null)).isNotNull();
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.readImage(other, image, owner));
        posts.updatePost(owner, id, new UpdatePostRequest("报名", "活动签到", List.of(), null));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.readImage(id, image, null));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.readImage(id, image, peer));
        assertThat(posts.readImage(id, image, owner)).isNotNull();
        assertThat(posts.readImage(id, image, asCaller(admin, UserRole.ADMIN, false))).isNotNull();
        tickets.decide(pendingTicket(id), admin, true, null);
        posts.updatePost(owner, id, new UpdatePostRequest("报名", "公开信息", List.of(), List.of()));
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.readImage(id, image, owner));
    }

    @Test
    void listedPostsExposeCoverImageAndImageCount() {
        long illustrated = posts.createPost(owner, new CreatePostRequest("求图", "两张图", List.of()),
                List.of(postImage(), postImage())).id();
        long plain = posts.createPost(owner, new CreatePostRequest("纯文字", "没有配图", List.of())).id();
        var firstFileId = posts.detail(illustrated, null, false).images().get(0).id();
        var byId = posts.listPosts(null, null, null, 1, 50).items().stream()
                .collect(java.util.stream.Collectors.toMap(view -> view.id(), view -> view));

        assertThat(byId.get(illustrated).imageCount()).isEqualTo(2);
        assertThat(byId.get(illustrated).coverUrl()).endsWith("/posts/" + illustrated + "/images/" + firstFileId);
        assertThat(byId.get(plain).imageCount()).isZero();
        assertThat(byId.get(plain).coverUrl()).isNull();
    }

    @Test
    void multipartPostEditCanExplicitlyClearImagesWithoutUploadingNewFiles() throws Exception {
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of()),
                List.of(postImage())).id();
        byte[] data = """
                {"title":"课程资料更新","content":"新的内容","tags":["资料"],"keepFileIds":[]}
                """.getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart(HttpMethod.PUT, "/posts/" + postId)
                        .file(new MockMultipartFile("data", "", "application/json", data))
                        .header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("课程资料更新"));
        assertThat(posts.detail(postId, null, false).images()).isEmpty();
    }

    @Test
    void multipartPostEditAppendsImagesWhenKeepFileIdsIsOmittedAndEnforcesTheTotalLimit() throws Exception {
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of()),
                Collections.nCopies(8, postImage())).id();
        var previousIds = posts.detail(postId, null, false).images().stream().map(FileView::id).toList();
        byte[] data = """
                {"title":"课程资料更新","content":"新的内容","tags":["资料"]}
                """.getBytes(StandardCharsets.UTF_8);
        var edit = multipart(HttpMethod.PUT, "/posts/" + postId)
                .file(new MockMultipartFile("data", "", "application/json", data))
                .file(postImage())
                .header("Authorization", bearer(owner, UserRole.USER));
        mvc.perform(edit).andExpect(status().isOk());
        var nextIds = posts.detail(postId, null, false).images().stream().map(FileView::id).toList();
        assertThat(nextIds).hasSize(9).doesNotHaveDuplicates();
        assertThat(nextIds.subList(0, previousIds.size())).containsExactlyElementsOf(previousIds);
        mvc.perform(edit).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}
