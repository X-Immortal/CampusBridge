package com.campusbridge.community;

import com.campusbridge.community.controller.PostController;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.service.PostService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.support.ControllerTestSupport;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static com.campusbridge.support.TestIds.uid;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostControllerTest extends ControllerTestSupport {
    private final PostService posts = mock(PostService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new PostController(posts, mock(ReplyService.class)));
    }

    @Test
    void postCreationRejectsBlankTitle() throws Exception {
        assertInvalidPost("/posts", """
                {"title":" ","content":"text"}
                """, "title");
        verifyNoInteractions(posts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"title", "content"})
    void postUpdateRequiresBothTitleAndContent(String field) throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        body.putArray("tags");
        body.remove(field);
        mvc.perform(put("/posts/" + uid(1)).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        verifyNoInteractions(posts);
    }

    @Test
    void completePostUpdateReachesService() throws Exception {
        mvc.perform(put("/posts/" + uid(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated title\",\"content\":\"Updated content\",\"tags\":[]}"))
                .andExpect(status().isOk());
        verify(posts).updatePost(eq(uid(7)), eq(uid(1)), any(UpdatePostRequest.class));
    }

    @Test
    void postStateActionsUseDedicatedEndpoints() throws Exception {
        mvc.perform(post("/posts/" + uid(1) + "/close")).andExpect(status().isOk());
        mvc.perform(post("/posts/" + uid(1) + "/reopen")).andExpect(status().isOk());
        verify(posts).closePost(uid(7), uid(1));
        verify(posts).reopenPost(uid(7), uid(1));
    }

    @Test
    void postTagsRejectOverLimitAndRequireAListWhenEditing() throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        body.putArray("tags").add("一").add("二").add("三").add("四").add("五").add("六");
        mvc.perform(post("/posts").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
        body.remove("tags");
        mvc.perform(put("/posts/" + uid(1)).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(posts);
    }

    @Test
    void postTagsAreValidatedAfterTrimmingBeforeReachingTheService() throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        String tag = "字".repeat(19) + "🌷";
        for (String invalid : new String[] {null, "　 ", " " + tag + "字 "}) {
            body.putArray("tags").add(invalid);
            for (var request : List.of(post("/posts"), put("/posts/" + uid(1)))) {
                mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.errors[*].field", hasItem("tags[0]")));
            }
        }
        verifyNoInteractions(posts);
        body.putArray("tags").add("　" + tag + " ");
        mvc.perform(post("/posts").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isCreated());
        mvc.perform(put("/posts/" + uid(1)).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isOk());
        verify(posts).createPost(uid(7), new CreatePostRequest("标题", "正文", List.of(tag)));
        verify(posts).updatePost(uid(7), uid(1), new UpdatePostRequest("标题", "正文", List.of(tag), null));
    }
}
