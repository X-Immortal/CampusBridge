package com.campusbridge.chat;

import com.campusbridge.chat.controller.ConversationController;
import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.support.ControllerTestSupport;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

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
        for (String part : List.of("null", "{}", "{\"type\":\"draft\",\"draftId\":1}",
                "{\"type\":\"task\",\"taskId\":0}", "{\"type\":\"reply\",\"replyId\":1}")) {
            mvc.perform(post("/conversations/8/messages").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"content\":[" + part + "]}")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void textAndImageMessagesBindOnlyTheirOwnPayloads() throws Exception {
        String path = "/conversations/8/messages";
        var context = new MessageContext(MessageContextType.POST, 2L);
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":[{"type":"text","text":"约在校门口"},{"type":"post","postId":2}]}
                                """))
                .andExpect(status().isCreated());
        var image = png("file", "fixture.png");
        var part = new MockMultipartFile("context", "", "application/json", json.writeValueAsBytes(context));
        mvc.perform(multipart(path + "/image").file(image).file(part)).andExpect(status().isCreated());
        mvc.perform(multipart(path).file(image)).andExpect(status().isUnsupportedMediaType());
        verify(conversations).sendMessage(7L, 8L, new SendMessageRequest(
                List.of(new MessagePart.Text("约在校门口"), new MessagePart.Post(2L))));
        verify(conversations).sendImageMessage(7L, 8L, image, context);
    }
}
