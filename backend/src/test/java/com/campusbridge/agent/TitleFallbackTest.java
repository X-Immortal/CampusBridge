package com.campusbridge.agent;

import com.campusbridge.domain.DraftField;
import com.campusbridge.domain.TaskDraft;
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
}
