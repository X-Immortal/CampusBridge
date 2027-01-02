package com.campusbridge.common.web;

import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.community.dto.view.PinnedReplyView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.campusbridge.support.TestIds.uid;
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
    void taskViewKeepsTheVersionSeenByTheCaller() {
        Task entity = new Task();
        entity.setTermsVersion(2);
        TaskView view = TaskView.from(entity);
        entity.setTermsVersion(3);
        assertThat(view.termsVersion()).isEqualTo(2);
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
                        "deadline", "deliveryDeadline", "rewardType",
                        "rewardDescription", "rewardAmount", "completionStandard", "requiresProof",
                        "termsVersion", "routeHint", "acceptedAt", "completedAt", "cancelledAt",
                        "cancellationReason", "candidateCount", "rejectionReason",
                        "requesterReputation", "providerReputation", "status", "createdAt", "updatedAt");
        var task = TaskView.from(new Task());
        return Stream.of(
                Arguments.of(new PinnedReplyView(uid(1), uid(2)), List.of(
                        "postId", "pinnedReplyId")),
                Arguments.of(task, taskFields.stream()
                        .filter(field -> !field.endsWith("Reputation")).toList()),
                Arguments.of(new TaskListItemView(task, null, null), taskFields),
                Arguments.of(new PostView(null, null, null, null, List.of(), null, null, null,
                        null, null, null, null, null, 0, null, null, null, null), List.of(
                        "id", "authorId", "authorName", "authorAvatarUrl", "tags", "title", "content",
                        "status", "replyCount", "likeCount", "markCount", "pinnedReplyId", "coverUrl",
                        "imageCount", "createdAt", "updatedAt", "viewerLiked", "viewerMarked")),
                Arguments.of(new ReplyView(null, null, null, null, null, null, null, null, null,
                        null, null, null, false), List.of(
                        "id", "postId", "authorId", "rootReplyId", "parentReplyId", "content", "status", "likeCount",
                        "createdAt", "authorName", "authorAvatarUrl", "parentAuthorName", "likedByCurrentUser",
                        "childCount", "childPreview")),
                Arguments.of(new ConversationView(null, null, null, null, 0, null, null, null, 0, null, null),
                        List.of("id", "peerUserId", "peerNickname", "peerAvatarUrl", "lastSequence",
                        "lastReadSequence", "lastMessageAt", "lastMessagePreview", "unreadCount", "lastReadAt",
                        "createdAt")));
    }
}
