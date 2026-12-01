package com.campusbridge.ai;

import com.campusbridge.domain.DraftField;
import com.campusbridge.domain.TaskDraft;
import com.campusbridge.dto.request.RequestDtos;
import com.campusbridge.dto.view.TaskView;
import com.campusbridge.service.TaskService;
import com.campusbridge.tool.ServiceTaskCommandAdapter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 覆盖 {@link ServiceTaskCommandAdapter} 到 1.0 {@link TaskService} 的映射边界与隐私脱敏（P1-2）。
 */
class ServiceTaskCommandAdapterTest {

    @Test
    void adapterDescriptionNeverIncludesRawGoalAndRedactsDormRoom() {
        TaskService taskService = mock(TaskService.class);
        TaskView view = new TaskView();
        view.setId(501L);
        when(taskService.createTask(eq(1L), any())).thenReturn(view);

        ServiceTaskCommandAdapter adapter = new ServiceTaskCommandAdapter(taskService);
        TaskDraft draft = AiFixture.completeDraft();
        draft.put(DraftField.GOAL, "我脚受伤住在5号宿舍楼502室，帮取快递，不要暴露门牌号", TaskDraft.Source.USER);
        draft.put(DraftField.DELIVERY_LOCATION, "5号宿舍楼502室门口", TaskDraft.Source.USER);
        draft.put(DraftField.SHARE_DORM_ROOM, false, TaskDraft.Source.USER);

        Long createdId = adapter.createTask(1L, draft);
        assertThat(createdId).isEqualTo(501L);

        ArgumentCaptor<RequestDtos.CreateTaskRequest> captor =
                ArgumentCaptor.forClass(RequestDtos.CreateTaskRequest.class);
        verify(taskService).createTask(eq(1L), captor.capture());
        String description = captor.getValue().getDescription();
        assertThat(description).doesNotContain("脚受伤");
        assertThat(description).doesNotContain("502");
        assertThat(description).contains("取件地点：北门菜鸟驿站");
        assertThat(description).contains("完成标准：");
    }
}
