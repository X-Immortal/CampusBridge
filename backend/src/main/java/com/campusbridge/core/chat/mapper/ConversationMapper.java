package com.campusbridge.core.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.chat.entity.Conversation;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ConversationMapper extends BaseMapper<Conversation> {
    @Select("SELECT * FROM conversations WHERE user_a_id=#{a} AND user_b_id=#{b} FOR UPDATE")
    Conversation lockPair(long a, long b);

    @Insert("""
            INSERT INTO conversations(user_a_id,user_b_id) VALUES(#{a},#{b})
            ON DUPLICATE KEY UPDATE id=id
            """)
    void ensurePair(long a, long b);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM conversation_participants
                WHERE conversation_id=#{id} AND user_id=#{userId})
            """)
    boolean hasParticipant(long id, long userId);

    @Insert("""
            INSERT INTO conversation_participants(conversation_id,user_id)
            VALUES(#{conversationId},#{a}),(#{conversationId},#{b})
            """)
    int addParticipants(long conversationId, long a, long b);

    @Update("UPDATE conversations SET created_at=CURRENT_TIMESTAMP WHERE id=#{id}")
    void activate(long id);

    Conversation owned(@Param("id") long id, @Param("userId") long userId);

    Conversation ownedForRead(@Param("id") long id, @Param("userId") long userId);

    Conversation ownedForUpdate(@Param("id") long id, @Param("userId") long userId);

    @Update("""
            UPDATE conversations SET last_message_id=#{messageId}, last_message_at=CURRENT_TIMESTAMP
            WHERE id=#{conversationId}
            """)
    int setLatest(long conversationId, long messageId);

    @Update("""
            UPDATE conversation_participants SET last_read_message_id=#{latest}, last_read_at=CURRENT_TIMESTAMP
            WHERE conversation_id=#{conversationId} AND user_id=#{userId} AND last_read_message_id < #{latest}
            """)
    int acknowledge(long conversationId, long userId, long latest);

    List<Conversation> unacknowledged(@Param("userId") long userId);

    boolean hasUnread(@Param("id") long id, @Param("userId") long userId);

    Page<ConversationView.Row> list(Page<ConversationView.Row> page, long userId);
    ConversationView.Row view(long id, long userId);

    long unread(@Param("userId") long userId);
}
