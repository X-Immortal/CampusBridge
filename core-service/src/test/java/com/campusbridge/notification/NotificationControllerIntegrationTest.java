package com.campusbridge.notification;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.service.NotificationService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.campusbridge.support.TestCaller.SESSION;
import static com.campusbridge.support.TestIds.uid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationControllerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JwtTokenIssuer jwt;
    @MockitoBean NotificationService notifications;

    @Test
    void notificationRoutesRequireAuthentication() throws Exception {
        mvc.perform(get("/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/notifications/unread-count")).andExpect(status().isUnauthorized());
        mvc.perform(post("/notifications/" + uid(1) + "/read")).andExpect(status().isUnauthorized());
        mvc.perform(post("/notifications/read-all")).andExpect(status().isUnauthorized());
        verifyNoInteractions(notifications);
    }

    @Test
    void listBindsTypedFiltersAndReturnsIndependentRecords() throws Exception {
        String token = token();
        var first = new NotificationView(uid(11), NotificationType.APPLICATION_CREATED, "申请", "正文",
                RelatedType.TASK, uid(9), null, LocalDateTime.now(), null, null, null, false, null, null, null);
        var second = new NotificationView(uid(12), NotificationType.COMPLETION_CONFIRMED, "完成", "正文",
                RelatedType.TASK, uid(9), null, LocalDateTime.now(), null, null, null, false, null, null, null);
        when(notifications.list(eq(uid(1)), any(NotificationQuery.class)))
                .thenReturn(new PagedResult<>(List.of(first, second), 1, 20, 2L));
        mvc.perform(get("/notifications").header("Authorization", token)
                        .param("types", "APPLICATION_CREATED,COMPLETION_CONFIRMED").param("unreadOnly", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("APPLICATION_CREATED"))
                .andExpect(jsonPath("$.data.items[0].relatedId").value(uid(9).toString()))
                .andExpect(jsonPath("$.data.items[0].conversationId").doesNotExist());
        verify(notifications).list(eq(uid(1)), argThat(q -> q.isUnreadOnly() && q.getTypes().size() == 2));
    }

    @Test
    void invalidFilterAndPaginationAreRejectedBeforeQuerying() throws Exception {
        String token = token();
        mvc.perform(get("/notifications").header("Authorization", token).param("types", "invalid-type"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/notifications").header("Authorization", token).param("size", "101"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(notifications);
    }

    private String token() {
        return "Bearer " + jwt.issueAccessToken(uid(1), UserRole.USER, true, SESSION);
    }
}
