package com.campusbridge.integration;

import com.campusbridge.community.controller.PostController;
import com.campusbridge.community.service.PostService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.support.ControllerTestSupport;
import com.campusbridge.task.controller.DisputeController;
import com.campusbridge.task.controller.TaskController;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.TestImages.png;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AttachmentLimitTest extends ControllerTestSupport {
    private final PostService posts = mock(PostService.class);
    private final CompletionService completions = mock(CompletionService.class);
    private final DisputeService disputes = mock(DisputeService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new PostController(posts, mock(ReplyService.class)),
                new TaskController(mock(TaskService.class), completions, mock(TaskApplicationService.class)),
                new DisputeController(disputes));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/posts", "/posts/01950000-0000-7000-8000-000000000001",
            "/tasks/01950000-0000-7000-8000-000000000001/completion",
            "/tasks/01950000-0000-7000-8000-000000000001/disputes",
            "/disputes/01950000-0000-7000-8000-000000000001/evidence/images"})
    void tenImagesAreRejectedBeforeCallingTheService(String path) throws Exception {
        var request = multipart(path.equals("/posts/01950000-0000-7000-8000-000000000001")
                ? HttpMethod.PUT : HttpMethod.POST, path);
        var body = switch (path) {
            case "/posts", "/posts/01950000-0000-7000-8000-000000000001"
                    -> "{\"title\":\"求助\",\"content\":\"课程资料\",\"tags\":[]}";
            case "/tasks/01950000-0000-7000-8000-000000000001/completion" -> "{\"description\":\"已交付\"}";
            case "/tasks/01950000-0000-7000-8000-000000000001/disputes" -> "{\"reason\":\"缺少材料\"}";
            default -> null;
        };
        if (body != null) {
            request.file(new MockMultipartFile("data", "", "application/json",
                    body.getBytes(StandardCharsets.UTF_8)));
        }
        for (int i = 0; i < 10; i++) {
            request.file(png("files", i + ".png"));
        }
        mvc.perform(request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("files")));
        verifyNoInteractions(posts, completions, disputes);
    }
}
