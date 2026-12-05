package com.campusbridge.core.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.chat.entity.Message;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {
    Message selectOwnedById(@Param("id") Long id, @Param("ownerId") Long ownerId);

    default List<Message> after(long conversationId, long after, int size) {
        return selectList(Page.of(1, size, false), Wrappers.<Message>lambdaQuery()
                .eq(Message::getConversationId, conversationId)
                .gt(Message::getId, after)
                .orderByAsc(Message::getId));
    }

    default List<Message> before(long conversationId, Long before, int size) {
        return selectList(Page.of(1, size, false), Wrappers.<Message>lambdaQuery()
                .eq(Message::getConversationId, conversationId)
                .lt(before != null, Message::getId, before)
                .orderByDesc(Message::getId));
    }
}
