package com.campusbridge.core.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbridge.core.chat.entity.Message;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MessageMapper extends BaseMapper<Message> {
    @Select("""
            SELECT m.* FROM messages m JOIN conversation_participants p ON p.conversation_id=m.conversation_id
            WHERE m.id=#{id} AND p.user_id=#{ownerId}
            """)
    Message selectOwnedById(Long id, Long ownerId);

    @Select("""
            SELECT * FROM messages WHERE conversation_id=#{conversationId} AND id>#{after}
            ORDER BY id LIMIT #{size}
            """)
    List<Message> after(long conversationId, long after, int size);

    @Select("""
            SELECT * FROM messages WHERE conversation_id=#{conversationId} AND (#{before} IS NULL OR id<#{before})
            ORDER BY id DESC LIMIT #{size}
            """)
    List<Message> before(long conversationId, Long before, int size);
}
