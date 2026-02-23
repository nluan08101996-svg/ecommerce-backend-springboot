package projectSem4.com.model.repositories;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import projectSem4.com.dto.ConversationSidebarDTO;
import projectSem4.com.model.entities.Conversation;
import projectSem4.com.model.entities.Message;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class MessageRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void logSingletonInstance() {
        System.out.println("✅ MessageRepository initialized. hashCode: " + System.identityHashCode(this));
    }

    private final RowMapper<Message> rowMapper = (rs, rowNum) -> {
        Message m = new Message();
        m.setMessageId(rs.getInt("MessageID"));
        m.setConversationId(rs.getInt("ConversationID"));
        m.setSenderId(rs.getInt("SenderID"));
        m.setContent(rs.getString("Content"));

        Timestamp tsCreated = rs.getTimestamp("CreatedAt");
        m.setCreatedAt(tsCreated != null ? tsCreated.toLocalDateTime() : null);

        // IsRead: nếu DB cho phép null thì dùng getObject để an toàn
        Integer isReadInt = rs.getObject("IsRead", Integer.class); // 0/1/null
        if (isReadInt == null) {
            m.setIsRead(null);
        } else {
            m.setIsRead(isReadInt == 1);
        }

        // ✅ đúng tên cột theo DB (snake_case)
        m.setMediaUrl(rs.getString("media_url"));
        m.setMediaType(rs.getObject("media_type", Integer.class));

        return m;
    };

    /* ================== CRUD & Query ================== */

    public Message insert(Message m) {
        // ✅ đúng tên cột theo DB
        String sql = """
                INSERT INTO Messages (ConversationID, SenderID, Content, CreatedAt, IsRead, media_url, media_type)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try {
            KeyHolder keyHolder = new GeneratedKeyHolder();

            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);

                ps.setInt(1, m.getConversationId());
                ps.setInt(2, m.getSenderId());
                ps.setString(3, m.getContent());

                LocalDateTime createdAt = (m.getCreatedAt() != null) ? m.getCreatedAt() : LocalDateTime.now();
                ps.setTimestamp(4, Timestamp.valueOf(createdAt));

                Boolean isRead = (m.getIsRead() != null) ? m.getIsRead() : Boolean.FALSE;
                ps.setInt(5, isRead ? 1 : 0); // IsRead thường là bit/int -> setInt an toàn

                if (m.getMediaUrl() != null && !m.getMediaUrl().isBlank()) {
                    ps.setString(6, m.getMediaUrl());
                } else {
                    ps.setNull(6, Types.VARCHAR);
                }

                if (m.getMediaType() != null) {
                    ps.setInt(7, m.getMediaType());
                } else {
                    ps.setNull(7, Types.INTEGER);
                }

                return ps;
            }, keyHolder);

            Number key = keyHolder.getKey();
            if (key != null) {
                m.setMessageId(key.intValue());
            }

            // đảm bảo createdAt/isRead có giá trị sau insert
            if (m.getCreatedAt() == null) m.setCreatedAt(LocalDateTime.now());
            if (m.getIsRead() == null) m.setIsRead(false);

        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] insert error: " + ex.getMessage());
            ex.printStackTrace();
        }

        return m;
    }

    public List<Message> findByConversationId(Integer conversationId) {
        // ✅ tránh SELECT * để khỏi “lệch schema”
        String sql = """
                SELECT
                    MessageID, ConversationID, SenderID, Content, CreatedAt, IsRead, media_url, media_type
                FROM Messages
                WHERE ConversationID = ?
                ORDER BY CreatedAt ASC, MessageID ASC
                """;
        try {
            return jdbcTemplate.query(sql, rowMapper, conversationId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] findByConversationId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public List<Message> findByConversationIdAndAfterTime(Integer conversationId, LocalDateTime afterTime) {
        String sql = """
                SELECT
                    MessageID, ConversationID, SenderID, Content, CreatedAt, IsRead, media_url, media_type
                FROM Messages
                WHERE ConversationID = ?
                  AND CreatedAt > ?
                ORDER BY CreatedAt ASC, MessageID ASC
                """;
        try {
            return jdbcTemplate.query(sql, rowMapper, conversationId, Timestamp.valueOf(afterTime));
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] findByConversationIdAndAfterTime error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    /** Đánh dấu tin nhắn là đã đọc (cho user hiện tại) */
    public int markAsReadForUser(Integer conversationId, Integer userId) {
        String sql = """
                UPDATE Messages
                SET IsRead = 1
                WHERE ConversationID = ?
                  AND SenderID <> ?
                  AND (IsRead = 0 OR IsRead IS NULL)
                """;
        try {
            return jdbcTemplate.update(sql, conversationId, userId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] markAsReadForUser error: " + ex.getMessage());
            ex.printStackTrace();
            return 0;
        }
    }
    
    public List<ConversationSidebarDTO> findSidebarByUserId(Integer userId) {
        String sql = """
                SELECT c.ConversationID, c.Type, c.CreatedAt, cp.UserID, u.FullName, u.AvatarUrl
                FROM Conversations c
                JOIN ConversationParticipants cp ON c.ConversationID = cp.ConversationID
                JOIN Users u ON cp.UserID = u.UserID
                WHERE cp.UserID = ?
                ORDER BY c.CreatedAt DESC
                """;
        try {
            List<ConversationSidebarDTO> sidebarConversations = jdbcTemplate.query(sql, (rs, rowNum) -> {
                ConversationSidebarDTO sidebar = new ConversationSidebarDTO();
                sidebar.setConversationId(rs.getInt("ConversationID"));
                sidebar.setOtherUserId(rs.getInt("UserID"));
                sidebar.setTitle(rs.getString("FullName"));
                sidebar.setAvatarUrl(rs.getString("AvatarUrl"));
                sidebar.setLastMessageAt(rs.getTimestamp("CreatedAt").toLocalDateTime());
                // Set unread count and last message preview here
                return sidebar;
            }, userId);

            return sidebarConversations;
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] findSidebarByUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public Integer getOtherUserId(Conversation conversation, Integer currentUserId) {
        String sql = """
                SELECT UserID
                FROM ConversationParticipants
                WHERE ConversationID = ?
                  AND UserID <> ?
                """;
        try {
            return jdbcTemplate.queryForObject(sql, Integer.class, conversation.getConversationId(), currentUserId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] getOtherUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }

    public Optional<Message> findLastMessageForConversation(Integer conversationId) {
        String sql = """
                    SELECT TOP 1 MessageID, ConversationID, SenderID, Content, CreatedAt, IsRead, media_url, media_type
                    FROM Messages
                    WHERE ConversationID = ?
                    ORDER BY CreatedAt DESC
                    """;
        try {
            List<Message> messages = jdbcTemplate.query(sql, rowMapper, conversationId);
            return messages.stream().findFirst();
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] findLastMessageForConversation error: " + ex.getMessage());
            ex.printStackTrace();
            return Optional.empty();
        }
    }

    public Integer countUnreadMessages(Integer conversationId, Integer userId) {
        String sql = """
                SELECT COUNT(*)
                FROM Messages
                WHERE ConversationID = ?
                  AND SenderID <> ?
                  AND (IsRead = 0 OR IsRead IS NULL)
                """;
        try {
            return jdbcTemplate.queryForObject(sql, Integer.class, conversationId, userId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [MessageRepository] countUnreadMessages error: " + ex.getMessage());
            ex.printStackTrace();
            return 0;
        }
    }
}
