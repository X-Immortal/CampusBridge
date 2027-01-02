package com.campusbridge.chat;

import com.campusbridge.chat.controller.ConversationController;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.support.ControllerTestSupport;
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
    void textAndImageMessagesBindOnlyTheirOwnPayloads() throws Exception {
        String path = "/conversations/" + uid(8) + "/messages";
        var context = new MessageContext(MessageContextType.POST, uid(2));
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"约在校门口",
                                "context":{"type":"POST","id":"01950000-0000-7000-8000-000000000002"}}
                                """))
                .andExpect(status().isCreated());
        var image = png("file", "fixture.png");
        var part = new MockMultipartFile("context", "", "application/json", json.writeValueAsBytes(context));
        mvc.perform(multipart(path + "/image").file(image).file(part)).andExpect(status().isCreated());
        mvc.perform(multipart(path).file(image)).andExpect(status().isUnsupportedMediaType());
        verify(conversations).sendMessage(uid(7), uid(8), new SendMessageRequest("约在校门口", context));
        verify(conversations).sendImageMessage(uid(7), uid(8), image, context);
    }
}
