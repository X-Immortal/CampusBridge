package com.campusbridge.ai.agent;

import com.campusbridge.ai.domain.DraftField;
import com.campusbridge.ai.domain.TaskDraft;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 真模型可能只给槽位、不给标题；业务层要求 title，这里锁住兜底行为。 */
class TitleFallbackTest {

    @Test
    void llm没给标题时用目标原话兜底() {
        TaskDraft draft = new TaskDraft();
        draft.put(DraftField.GOAL, "今晚九点去北门菜鸟驿站帮我取三个快递", TaskDraft.Source.USER);

        AgentOrchestrator.ensureTitle(draft);

        assertThat(draft.text(DraftField.TITLE)).isNotBlank();
        assertThat(draft.text(DraftField.TITLE).length()).isLessThanOrEqualTo(24);
        assertThat(draft.sourceOf(DraftField.TITLE)).isEqualTo(TaskDraft.Source.INFERRED);
    }

    @Test
    void 已有标题不覆盖() {
        TaskDraft draft = new TaskDraft();
        draft.put(DraftField.GOAL, "取快递", TaskDraft.Source.USER);
        draft.put(DraftField.TITLE, "帮取三个快递", TaskDraft.Source.USER);

        AgentOrchestrator.ensureTitle(draft);

        assertThat(draft.text(DraftField.TITLE)).isEqualTo("帮取三个快递");
        assertThat(draft.sourceOf(DraftField.TITLE)).isEqualTo(TaskDraft.Source.USER);
    }

    @Test
    void 未授权共享宿舍号时兜底标题绝不泄露房号() {
        TaskDraft draft = new TaskDraft();
        draft.put(DraftField.GOAL, "今晚九点送到5号宿舍楼502室帮我取快递", TaskDraft.Source.USER);
        draft.put(DraftField.LOCATION, "北门菜鸟驿站", TaskDraft.Source.USER);
        draft.put(DraftField.SHARE_DORM_ROOM, false, TaskDraft.Source.USER);

        AgentOrchestrator.ensureTitle(draft);

        assertThat(draft.text(DraftField.TITLE)).isNotBlank();
        assertThat(draft.text(DraftField.TITLE)).doesNotContain("502");
    }

    @Test
    void 仅含宿舍号的目标未授权时回退公开槽位安全标题() {
        TaskDraft draft = new TaskDraft();
        draft.put(DraftField.GOAL, "502室", TaskDraft.Source.USER);
        draft.put(DraftField.LOCATION, "北门菜鸟驿站", TaskDraft.Source.USER);
        draft.put(DraftField.ITEM_COUNT, 2, TaskDraft.Source.USER);

        AgentOrchestrator.ensureTitle(draft);

        assertThat(draft.text(DraftField.TITLE)).doesNotContain("502");
        assertThat(draft.text(DraftField.TITLE)).contains("北门菜鸟驿站");
    }
}
