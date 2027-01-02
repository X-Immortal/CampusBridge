package com.campusbridge.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.chat.dto.view.ConversationView;
import com.campusbridge.chat.entity.Conversation;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ConversationMapper extends BaseMapper<Conversation> {
    @Select("SELECT * FROM conversations WHERE user_a_id=#{a} AND user_b_id=#{b} FOR UPDATE")
    Conversation lockPair(UUID a, UUID b);

    @Insert("""
            INSERT INTO conversations(id,user_a_id,user_b_id) VALUES(#{id},#{a},#{b})
            ON DUPLICATE KEY UPDATE id=id
            """)
    void ensurePair(UUID id, UUID a, UUID b);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM conversation_participants
                WHERE conversation_id=#{id} AND user_id=#{userId})
            """)
    boolean hasParticipant(UUID id, UUID userId);

    @Insert("""
            INSERT INTO conversation_participants(conversation_id,user_id)
            VALUES(#{conversationId},#{a}),(#{conversationId},#{b})
            """)
    int addParticipants(UUID conversationId, UUID a, UUID b);

    @Update("UPDATE conversations SET created_at=CURRENT_TIMESTAMP WHERE id=#{id}")
    void activate(UUID id);

    Conversation owned(@Param("id") UUID id, @Param("userId") UUID userId);

    Conversation ownedForRead(@Param("id") UUID id, @Param("userId") UUID userId);

    Conversation ownedForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

    @Update("""
            UPDATE conversations SET last_sequence=#{sequence}, last_message_at=CURRENT_TIMESTAMP
            WHERE id=#{conversationId}
            """)
    int setLatest(UUID conversationId, long sequence);

    @Update("""
            UPDATE conversation_participants SET last_read_sequence=#{latest}, last_read_at=CURRENT_TIMESTAMP
            WHERE conversation_id=#{conversationId} AND user_id=#{userId} AND last_read_sequence < #{latest}
            """)
    int acknowledge(UUID conversationId, UUID userId, long latest);

    List<Conversation> unacknowledged(@Param("userId") UUID userId);

    boolean hasUnread(@Param("id") UUID id, @Param("userId") UUID userId);

    Page<ConversationView.Row> list(Page<ConversationView.Row> page, UUID userId);
    ConversationView.Row view(UUID id, UUID userId);

    long unread(@Param("userId") UUID userId);
}
