package com.campusbridge.schema;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** M2 第 ⑦ 条：投影阶段自动移除禁止动作，而不是整张卡拒绝。 */
class CardProjectorTest {

    private final SchemaValidator validator = new SchemaValidator();

    @Test
    void guestProjectionRemovesConfirmAndTokenButKeepsReadableBlocks() {
        UiCard confirmation = new UiCard(
                "1.0", "card-1", "s-1", null, 3, "confirmation", "确认一下",
                List.of(
                        CardBlock.text("确认后才会建单"),
                        CardBlock.summary(List.of(new SummaryRow("报酬", "8 元", "USER")))),
                List.of(
                        CardAction.confirm("confirm", "确认发布"),
                        CardAction.secondary("cancel", "取消"),
                        CardAction.secondary("open", "查看任务")),
                List.of(),
                "digest-1",
                new TokenView("v1.nonce.1.sig", "2026-12-01T00:00:00Z", "nonce", "digest-1"),
                "rule");

        assertThat(validator.validate(confirmation).valid()).isTrue();

        UiCard projected = CardProjector.project(confirmation, "guest");
        assertThat(projected.actions()).extracting(CardAction::actionId).containsExactly("open");
        assertThat(projected.token()).isNull();
        assertThat(projected.paramDigest()).isNull();
        assertThat(projected.blocks()).extracting(CardBlock::type).containsExactly("Text", "Summary");
        assertThat(validator.validate(projected).valid()).isTrue();
    }

    @Test
    void guestProjectionRemovesEditableFieldAndAnswerAction() {
        UiCard clarification = new UiCard(
                "1.0", "card-2", "s-2", null, 2, "clarification", "补两个信息",
                List.of(
                        CardBlock.text("还差一项"),
                        CardBlock.field("deadline", "截止时间", "", "今晚九点", true)),
                List.of(
                        CardAction.primary("answer", "补全并继续"),
                        CardAction.secondary("cancel", "取消")),
                List.of(),
                null, null, "rule");

        assertThat(validator.validate(clarification).valid()).isTrue();

        UiCard projected = CardProjector.project(clarification, "guest");
        assertThat(projected.blocks()).extracting(CardBlock::type).containsExactly("Text");
        assertThat(projected.actions()).extracting(CardAction::actionId).containsExactly("open");
        assertThat(validator.validate(projected).valid()).isTrue();
    }

    @Test
    void ownerSeesTheCardUnchanged() {
        UiCard card = new UiCard(
                "1.0", "card-3", "s-3", null, 1, "progress", "进度",
                List.of(CardBlock.progress("已发布", "done", "任务已写入")),
                List.of(CardAction.secondary("open", "查看任务")),
                List.of(), null, null, "rule");

        assertThat(CardProjector.project(card, "owner")).isSameAs(card);
        assertThat(validator.validate(CardProjector.project(card, "owner")).valid()).isTrue();
    }
}
