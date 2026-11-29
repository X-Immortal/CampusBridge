package com.campusbridge.schema;

import java.util.ArrayList;
import java.util.List;

/**
 * 卡片投影：同一张卡给不同身份看时，先裁掉当前身份不允许的动作和输入块，再交给
 * {@link SchemaValidator} 校验。M2 的「投影自动移除禁止动作」指的就是这一步。
 *
 * <p>它不是授权层：真正的写操作仍由工具网关/确认令牌拦截。这里只保证客户端拿到的
 * 视图里没有不该出现的按钮，避免「先渲染出来再拒绝」。</p>
 */
public final class CardProjector {

    public static final String OWNER = "owner";
    public static final String GUEST = "guest";

    private CardProjector() {
    }

    /**
     * @param card   服务端生成的完整卡片
     * @param viewer 身份：owner/requester（完整）、guest/visitor/third-party（只读）
     * @return 投影后的副本；owner 返回原对象
     */
    public static UiCard project(UiCard card, String viewer) {
        if (card == null || viewer == null) {
            return card;
        }
        if (!GUEST.equalsIgnoreCase(viewer)
                && !"visitor".equalsIgnoreCase(viewer)
                && !"third-party".equalsIgnoreCase(viewer)) {
            return card;
        }

        List<CardBlock> blocks = new ArrayList<>();
        if (card.blocks() != null) {
            for (CardBlock block : card.blocks()) {
                // 只读身份不拿输入控件：Field 会绑定 answer，Choice 会绑定 select。
                if ("Field".equals(block.type()) || "Choice".equals(block.type())) {
                    continue;
                }
                blocks.add(block);
            }
        }
        if (blocks.isEmpty()) {
            blocks.add(CardBlock.text("当前身份只能查看，不能操作这张卡。"));
        }

        List<CardAction> actions = new ArrayList<>();
        if (card.actions() != null) {
            for (CardAction action : card.actions()) {
                if ("open".equals(action.actionId()) || "retry".equals(action.actionId())) {
                    actions.add(action);
                }
            }
        }
        if (actions.isEmpty()) {
            actions.add(CardAction.secondary("open", "查看详情"));
        }

        // 令牌与摘要只属于原卡；投影后不能再拿它去确认。
        return new UiCard(
                card.schemaVersion(), card.cardId(), card.sessionId(), card.taskId(),
                card.taskVersion(), card.kind(), card.title(), blocks, actions,
                card.warnings(), null, null, card.generatedBy());
    }
}
