package com.campusbridge.core.integration;

import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.notification.service.NotificationService;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDateTime;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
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
class NotificationControllerIntegrationTest extends AuthenticatedSessionFixture {
    @Autowired MockMvc mvc;
    @Autowired JwtTokenIssuer jwt;
    @MockitoBean NotificationService notifications;
    @MockitoBean UserMapper users;

    @Test
    void notificationRoutesRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/notifications/1/read")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/notifications/read-all")).andExpect(status().isUnauthorized());
        verifyNoInteractions(notifications);
    }

    @Test
    void listBindsTypedFiltersAndReturnsIndependentRecords() throws Exception {
        String token = token();
        var first = new NotificationView(11L, NotificationType.APPLICATION_CREATED, "申请", "正文",
                RelatedType.TASK, 9L, null, LocalDateTime.now());
        var second = new NotificationView(12L, NotificationType.COMPLETION_CONFIRMED, "完成", "正文",
                RelatedType.TASK, 9L, null, LocalDateTime.now());
        when(notifications.list(eq(1L), any(NotificationQuery.class)))
                .thenReturn(new PagedResult<>(List.of(first, second), 1, 20, 2L));
        mvc.perform(get("/api/v1/notifications").header("Authorization", token)
                        .param("types", "APPLICATION_CREATED,COMPLETION_CONFIRMED").param("unreadOnly", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].type").value("APPLICATION_CREATED"))
                .andExpect(jsonPath("$.data.items[0].relatedId").value(9))
                .andExpect(jsonPath("$.data.items[0].conversationId").doesNotExist());
        verify(notifications).list(eq(1L), argThat(q -> q.isUnreadOnly() && q.getTypes().size() == 2));
    }

    @Test
    void invalidFilterAndPaginationAreRejectedBeforeQuerying() throws Exception {
        String token = token();
        mvc.perform(get("/api/v1/notifications").header("Authorization", token).param("types", "invalid-type"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/notifications").header("Authorization", token).param("size", "101"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(notifications);
    }

    private String token() {
        User user = new User();
        user.setId(1L);
        user.setEmail("notification@example.test");
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        when(users.selectSessionIdentity(1L)).thenReturn(user);
        return "Bearer " + jwt.issueAccessToken(1L, UserRole.USER, SESSION);
    }
}
