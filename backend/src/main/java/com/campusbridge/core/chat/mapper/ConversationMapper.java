package com.campusbridge.core.chat.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.chat.dto.view.ConversationView;
import com.campusbridge.core.chat.entity.Conversation;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ConversationMapper {
    String OWNED = """
            SELECT c.* FROM conversations c WHERE c.id=#{id} AND EXISTS (
                SELECT 1 FROM conversation_participants p WHERE p.conversation_id=c.id AND p.user_id=#{userId}
            )
            """;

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

    @Select(OWNED)
    Conversation owned(long id, long userId);

    @Select(OWNED + " FOR SHARE")
    Conversation ownedForRead(long id, long userId);

    @Select(OWNED + " FOR UPDATE")
    Conversation ownedForUpdate(long id, long userId);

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

    @Select("""
            SELECT c.* FROM conversations c JOIN conversation_participants p ON p.conversation_id=c.id
            WHERE p.user_id=#{userId} AND EXISTS (
                SELECT 1 FROM messages m WHERE m.conversation_id=c.id
                    AND m.id>p.last_read_message_id AND m.sender_id<>#{userId}
            ) ORDER BY c.id
            """)
    List<Conversation> unacknowledged(long userId);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM conversation_participants p
                JOIN messages m ON m.conversation_id=p.conversation_id
                WHERE p.conversation_id=#{id} AND p.user_id=#{userId}
                    AND m.id>p.last_read_message_id AND m.sender_id<>#{userId})
            """)
    boolean hasUnread(long id, long userId);

    Page<ConversationView> list(Page<ConversationView> page, long userId);
    ConversationView view(long id, long userId);

    @Select("""
            SELECT COUNT(*) FROM conversation_participants p JOIN messages m ON m.conversation_id=p.conversation_id
            WHERE p.user_id=#{userId} AND m.id>p.last_read_message_id AND m.sender_id<>p.user_id
            """)
    long unread(long userId);
}
