package com.campusbridge.core.common;

import com.campusbridge.core.community.dto.view.PinnedReplyView;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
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
        TaskView guestView = view.withoutPrivateDeliveryDetails();

        assertThat(guestView.currentFulfillmentId()).isEqualTo(2L);
        assertThat(guestView.routeHint()).isNull();
        assertThat(view.routeHint()).isEqualTo("Internal route");
        assertThat(entity.getCurrentFulfillmentId()).isEqualTo(2L);
        assertThat(entity.getRouteHint()).isEqualTo("Internal route");
    }

    @Test
    void enumsKeepStableJsonCodes() throws Exception {
        var task = new Task();
        task.setStatus(TaskStatus.OPEN);
        task.setCategory(TaskCategory.ERRAND);
        JsonNode node = json.valueToTree(TaskView.from(task));
        assertThat(node.get("status").asText()).isEqualTo("OPEN");
        assertThat(node.get("category").asText()).isEqualTo("ERRAND");
        assertThat(ErrorCode.INVALID_REQUEST.getCode()).isEqualTo("INVALID_REQUEST");
        assertThat(json.readValue("\"DISMISSED\"", DecisionAction.class)).isEqualTo(DecisionAction.DISMISSED);
    }

    private static Stream<Arguments> existingResponseFields() {
        var taskFields = List.of(
                        "id", "requesterId", "providerId", "requesterName", "providerName", "category",
                        "matchingMode", "title", "description", "campus", "location", "deliveryLocation",
                        "deadline", "rewardType",
                        "rewardDescription", "rewardAmount", "completionStandard", "requiresProof",
                        "currentFulfillmentId", "routeHint",
                        "requesterReputation", "providerReputation", "status", "createdAt", "updatedAt");
        var task = TaskView.from(new Task());
        return Stream.of(
                Arguments.of(new PinnedReplyView(1L, 2L), List.of(
                        "postId", "pinnedReplyId")),
                Arguments.of(task, taskFields.stream()
                        .filter(field -> !field.endsWith("Reputation")).toList()),
                Arguments.of(new TaskListItemView(task, null, null), taskFields),
                Arguments.of(new PostView(null, null, null, null, List.of(), null, null, null,
                        null, null, null, null, null, null), List.of(
                        "id", "authorId", "authorName", "authorAvatarUrl", "tags", "title", "content",
                        "status", "replyCount", "likeCount", "markCount", "pinnedReplyId", "createdAt", "updatedAt")),
                Arguments.of(new ReplyView(null, null, null, null, null, null, null, null, null,
                        null, null, null, false), List.of(
                        "id", "postId", "authorId", "rootReplyId", "parentReplyId", "content", "status", "likeCount",
                        "createdAt", "authorName", "authorAvatarUrl", "parentAuthorName", "likedByCurrentUser",
                        "childCount", "childPreview")),
                Arguments.of(new ConversationView(null, null, null, null, null, null, null, null, null, null, null),
                        List.of("id", "peerUserId", "peerNickname", "peerAvatarUrl", "lastMessageId",
                        "lastReadMessageId", "lastMessageAt", "lastMessagePreview", "unreadCount", "lastReadAt",
                        "createdAt")));
    }
}
