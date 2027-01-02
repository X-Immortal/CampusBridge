package com.campusbridge.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.chat.entity.Message;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {
    Message selectOwnedById(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    default List<Message> after(UUID conversationId, long after, int size) {
        return selectList(Page.of(1, size, false), Wrappers.<Message>lambdaQuery()
                .eq(Message::getConversationId, conversationId)
                .gt(Message::getMessageSequence, after)
                .orderByAsc(Message::getMessageSequence));
    }

    default List<Message> before(UUID conversationId, Long before, int size) {
        return selectList(Page.of(1, size, false), Wrappers.<Message>lambdaQuery()
                .eq(Message::getConversationId, conversationId)
                .lt(before != null, Message::getMessageSequence, before)
                .orderByDesc(Message::getMessageSequence));
    }
}
