package com.campusbridge.discovery;

import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.discovery.dto.view.TaskReputation;
import com.campusbridge.discovery.service.impl.TaskReputationsImpl;
import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.review.dto.view.RatingSummary;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TaskReputationsTest {
    @Test
    void missingProfilesLeaveOnlyTheAffectedRoleWithoutReputation() {
        var reviews = mock(ReviewService.class);
        var summary = new RatingSummary(4.5, 6, 0.75, 3, 1.0, 4, 2);
        when(reviews.publicReputations(Set.of(uid(7), uid(8))))
                .thenReturn(Map.of(uid(7), new PublicReputation(uid(7), true, summary)));
        var requested = task(uid(1), uid(7), uid(8));
        var accepted = task(uid(2), uid(8), uid(7));

        var items = new TaskReputationsImpl(reviews).attach(List.of(requested, accepted));

        assertThat(items).containsExactly(
                new TaskListItemView(requested, new TaskReputation(uid(7), true, 6, 0.75, 4), null),
                new TaskListItemView(accepted, null, new TaskReputation(uid(7), true, 3, 1.0, 2)));
    }

    private TaskView task(UUID id, UUID requester, UUID provider) {
        var task = new Task();
        task.setId(id);
        task.setRequesterId(requester);
        task.setProviderId(provider);
        return TaskView.from(task);
    }
}
