package com.campusbridge.chat;

import com.campusbridge.chat.controller.ConversationController;
import com.campusbridge.chat.dto.MessageInput;
import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.support.ControllerTestSupport;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConversationControllerTest extends ControllerTestSupport {
    private final ConversationService conversations = mock(ConversationService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new ConversationController(conversations));
    }

    @Test
    void rejectsUnknownReferencesAndMissingIds() throws Exception {
        for (String part : List.of("null", "{}",
                "{\"type\":\"image\",\"fileId\":3}", "{\"type\":\"image\",\"index\":9}",
                "{\"type\":\"draft\",\"draftId\":1}",
                "{\"type\":\"task\",\"taskId\":0}", "{\"type\":\"reply\",\"replyId\":1}")) {
            mvc.perform(post("/conversations/" + uid(8) + "/messages").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"content\":[" + part + "]}")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void jsonAndMultipartUseOneMessageEndpoint() throws Exception {
        String path = "/conversations/" + uid(8) + "/messages";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":[{"type":"text","text":"约在校门口"},
                                            {"type":"post","postId":"01950000-0000-7000-8000-000000000002"}]}
                                """))
                .andExpect(status().isCreated());
        verify(conversations).sendMessage(uid(7), uid(8), new SendMessageRequest(
                List.of(new MessagePart.Text("约在校门口"), new MessagePart.Post(uid(2)))), List.of());
        var image = png("files", "fixture.png");
        var request = new SendMessageRequest(List.of(new MessagePart.Task(uid(2)), new MessageInput.Upload(0)));
        var part = new MockMultipartFile("data", "", "application/json", json.writeValueAsBytes(request));
        mvc.perform(multipart(path).file(image).file(part)).andExpect(status().isCreated());
        verify(conversations).sendMessage(uid(7), uid(8), request, List.of(image));
        var oversized = multipart(path).file(part);
        for (int i = 0; i < 10; i++) {
            oversized.file(image);
        }
        mvc.perform(oversized).andExpect(status().isBadRequest());
    }
}
