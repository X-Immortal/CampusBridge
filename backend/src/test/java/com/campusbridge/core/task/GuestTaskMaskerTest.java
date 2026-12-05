package com.campusbridge.core.task;

import com.campusbridge.core.task.support.GuestTaskMasker;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.TaskStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GuestTaskMaskerTest {

    @Test
    void guestRequestMasksSensitiveTaskFields() {
        TaskView task = sampleTask();

        TaskView masked = GuestTaskMasker.maskForGuest(task, null);

        assertThat(masked).isNotNull();
        assertThat(masked.title()).isEqualTo("帮取快递");
        assertThat(masked.requesterId()).isEqualTo(100L);
        assertThat(masked.providerId()).isNull();
        assertThat(masked.providerName()).isNull();
        assertThat(masked.routeHint()).isNull();
    }

    @Test
    void authenticatedRequestLeavesTaskUntouched() {
        TaskView task = sampleTask();

        TaskView result = GuestTaskMasker.maskForGuest(task, 42L);

        assertThat(result).isSameAs(task);
        assertThat(result.providerId()).isEqualTo(999L);
        assertThat(result.providerName()).isEqualTo("已选帮助者");
        assertThat(result.routeHint()).isEqualTo("走西门");
    }

    @Test
    void nullTaskPassesThrough() {
        assertThat(GuestTaskMasker.maskForGuest(null, null)).isNull();
        assertThat(GuestTaskMasker.maskForGuest(null, 1L)).isNull();
    }

    @Test
    void isAnonymousReflectsUserIdPresence() {
        assertThat(GuestTaskMasker.isAnonymous(null)).isTrue();
        assertThat(GuestTaskMasker.isAnonymous(0L)).isFalse();
        assertThat(GuestTaskMasker.isAnonymous(7L)).isFalse();
    }

    private TaskView sampleTask() {
        return new TaskView(10L, 100L, 999L, null, null, null, null, null, "已选帮助者", null, null,
                "帮取快递", null, null, null, null, null, null, null, null, null, null,
                "走西门", TaskStatus.OPEN, null, null);
    }
}
