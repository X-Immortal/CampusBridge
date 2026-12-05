package com.campusbridge.core.common;

import com.campusbridge.core.task.service.GuestTaskMasker;
import com.campusbridge.core.governance.dto.ResolveReports;
import com.campusbridge.core.community.dto.view.AcceptedReplyView;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ViewSerializationTest {
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    @ParameterizedTest
    @MethodSource("existingResponseFields")
    void viewKeepsTheExistingFlatJsonFields(Object view, List<String> expectedFields) {
        JsonNode node = json.valueToTree(view);
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        assertThat(names).containsExactlyInAnyOrderElementsOf(expectedFields);
    }

    @Test
    void hidingGuestFieldsOnTheViewDoesNotMutateThePersistenceEntity() {
        Task entity = new Task();
        entity.setId(10L);
        entity.setCurrentFulfillmentId(2L);
        entity.setRouteHint("Internal route");
        TaskView view = TaskView.from(entity);
        view.setProviderId(3L);
        view.setProviderName("Provider");

        GuestTaskMasker.maskForGuest(view, null);

        assertThat(view.getProviderId()).isNull();
        assertThat(view.getProviderName()).isNull();
        assertThat(view.getRouteHint()).isNull();
        assertThat(entity.getCurrentFulfillmentId()).isEqualTo(2L);
        assertThat(entity.getRouteHint()).isEqualTo("Internal route");
    }

    @Test
    void enumsKeepStableJsonCodes() throws Exception {
        TaskView task = new TaskView();
        task.setStatus(TaskStatus.OPEN);
        task.setCategory(TaskCategory.ERRAND);
        JsonNode node = json.valueToTree(task);
        assertThat(node.get("status").asText()).isEqualTo("OPEN");
        assertThat(node.get("category").asText()).isEqualTo("ERRAND");
        assertThat(ErrorCode.COMMON_001_VALIDATION_ERROR.getCode()).isEqualTo("COMMON_001_VALIDATION_ERROR");
        assertThat(json.readValue("{\"action\":\"DISMISSED\"}", ResolveReports.class).action())
                .isEqualTo(DecisionAction.DISMISSED);
    }

    private static Stream<Arguments> existingResponseFields() {
        return Stream.of(
                Arguments.of(new AcceptedReplyView(1L, 2L), List.of(
                        "postId", "acceptedReplyId")),
                Arguments.of(new TaskView(), List.of(
                        "id", "requesterId", "providerId", "requesterName", "providerName", "category",
                        "matchingMode", "title", "description", "campus", "location", "deliveryLocation",
                        "deadline", "rewardType",
                        "rewardDescription", "rewardAmount", "completionStandard", "requiresProof",
                        "sourceTaskId", "currentFulfillmentId", "routeHint",
                        "requesterReputation", "providerReputation", "status", "createdAt", "updatedAt")),
                Arguments.of(new PostView(), List.of(
                        "id", "authorId", "authorName", "category", "title", "content", "status", "replyCount",
                        "likeCount", "markCount", "acceptedReplyId", "createdAt", "updatedAt")),
                Arguments.of(new ReplyView(), List.of(
                        "id", "postId", "authorId", "parentReplyId", "content", "status", "likeCount", "createdAt",
                        "authorName")),
                Arguments.of(new ConversationView(), List.of(
                        "id", "peerUserId", "peerNickname", "lastMessageId", "lastReadMessageId",
                        "lastMessageAt", "lastMessagePreview", "unreadCount", "lastReadAt", "createdAt")));
    }
}
