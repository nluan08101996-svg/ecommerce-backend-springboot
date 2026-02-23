package projectSem4.com.model.repositories;

import jakarta.annotation.PostConstruct;
import projectSem4.com.dto.ConversationSidebarDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.Conversation;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class ConversationRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void logSingletonInstance() {
        System.out.println("✅ ConversationRepository initialized. hashCode: " + System.identityHashCode(this));
    }

    private RowMapper<Conversation> rowMapper = new RowMapper<Conversation>() {
        @Override
        public Conversation mapRow(ResultSet rs, int rowNum) throws SQLException {
            Conversation c = new Conversation();
            c.setConversationId(rs.getInt("ConversationID"));
            c.setType(rs.getString("Type"));

            // Kiểm tra giá trị RelatedID có null không
            int relatedId = rs.getInt("RelatedID");
            c.setRelatedId(rs.wasNull() ? null : relatedId);

            // Kiểm tra nếu tsCreated là null trước khi gọi toLocalDateTime()
            Timestamp tsCreated = rs.getTimestamp("CreatedAt");
            // Nếu Timestamp là null, gán CreatedAt cho null, nếu không thì chuyển thành LocalDateTime
            c.setCreatedAt(tsCreated != null ? tsCreated.toLocalDateTime() : null);

            return c;
        }
    };

    public Optional<Conversation> findById(Integer id) {
        String sql = "SELECT * FROM Conversations WHERE ConversationID = ?";
        try {
            List<Conversation> list = jdbcTemplate.query(sql, rowMapper, id);
            return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findById error: " + ex.getMessage());
            ex.printStackTrace();
            return Optional.empty();
        }
    }

    /** Tất cả conversation user tham gia (mọi type) */
//    public List<Conversation> findAllByUserId(Integer userId) {
//        String sql = """
//                SELECT c.*
//                FROM Conversations c
//                JOIN ConversationParticipants p ON c.ConversationID = p.ConversationID
//                WHERE p.UserID = ?
//                ORDER BY c.CreatedAt DESC
//                """;
//        try {
//            return jdbcTemplate.query(sql, rowMapper, userId);
//        } catch (DataAccessException ex) {
//            System.err.println("❌ [ConversationRepository] findAllByUserId error: " + ex.getMessage());
//            ex.printStackTrace();
//            return Collections.emptyList();
//        }
//    }
    public List<Conversation> findAllByUserId(Integer userId) {
        String sql = """
                SELECT c.*
                FROM Conversations c
                JOIN ConversationParticipants p ON c.ConversationID = p.ConversationID
                WHERE p.UserID = ?  -- Chỉ lấy các cuộc hội thoại có userId tham gia
                ORDER BY c.CreatedAt DESC
                """;
        try {
            return jdbcTemplate.query(sql, rowMapper, userId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findAllByUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    /** Tất cả conversation user tham gia theo type (BUYER_SELLER / SELLER_ADMIN) */
    public List<Conversation> findAllByUserIdAndType(Integer userId, String type) {
        String sql = """
                SELECT c.*
                FROM Conversations c
                JOIN ConversationParticipants p ON c.ConversationID = p.ConversationID
                WHERE p.UserID = ? AND c.Type = ?
                ORDER BY c.CreatedAt DESC
                """;
        try {
            return jdbcTemplate.query(sql, rowMapper, userId, type);
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findAllByUserIdAndType error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    /** Tìm 1-1 conversation giữa 2 user theo type */
    public Optional<Conversation> findByParticipantsAndType(Integer user1Id, Integer user2Id, String type) {
        String sql = """
                SELECT DISTINCT c.*
                FROM Conversations c
                JOIN ConversationParticipants p1 ON c.ConversationID = p1.ConversationID
                JOIN ConversationParticipants p2 ON c.ConversationID = p2.ConversationID
                WHERE p1.UserID = ? AND p2.UserID = ? AND c.Type = ?
                """;
        try {
            List<Conversation> list = jdbcTemplate.query(sql, rowMapper, user1Id, user2Id, type);
            return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findByParticipantsAndType error: " + ex.getMessage());
            ex.printStackTrace();
            return Optional.empty();
        }
    }

    public Conversation insert(Conversation c) {
        String sql = """
                INSERT INTO Conversations (Type, RelatedID, CreatedAt)
                VALUES (?, ?, ?)
                """;
        try {
            KeyHolder keyHolder = new GeneratedKeyHolder();

            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setString(1, c.getType());
                if (c.getRelatedId() != null) {
                    ps.setInt(2, c.getRelatedId());
                } else {
                    ps.setNull(2, Types.INTEGER);
                }
                LocalDateTime createdAt = c.getCreatedAt() != null ? c.getCreatedAt() : LocalDateTime.now();
                ps.setTimestamp(3, Timestamp.valueOf(createdAt));
                return ps;
            }, keyHolder);

            Number key = keyHolder.getKey();
            if (key != null) {
                c.setConversationId(key.intValue());
            }
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] insert error: " + ex.getMessage());
            ex.printStackTrace();
        }
        return c;
    }

    public int update(Conversation c) {
        String sql = """
                UPDATE Conversations
                SET Type = ?, RelatedID = ?
                WHERE ConversationID = ?
                """;
        try {
            return jdbcTemplate.update(sql, c.getType(), c.getRelatedId(), c.getConversationId());
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] update error: " + ex.getMessage());
            ex.printStackTrace();
            return 0;
        }
    }

    public Optional<Conversation> findByParticipantsTypeAndRelatedId(Integer user1Id, Integer user2Id, String type, Integer relatedId) {
        String sql = """
            SELECT DISTINCT c.*
            FROM Conversations c
            JOIN ConversationParticipants p1 ON c.ConversationID = p1.ConversationID
            JOIN ConversationParticipants p2 ON c.ConversationID = p2.ConversationID
            WHERE c.Type = ?
              AND (
                    (p1.UserID = ? AND p2.UserID = ?)
                 OR (p1.UserID = ? AND p2.UserID = ?)
              )
              AND (
                    (c.RelatedID IS NULL AND ? IS NULL)
                 OR (c.RelatedID = ?)
              )
            """;
        try {
            List<Conversation> list = jdbcTemplate.query(
                sql, rowMapper,
                type,
                user1Id, user2Id,
                user2Id, user1Id,
                relatedId, relatedId
            );
            return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findByParticipantsTypeAndRelatedId error: " + ex.getMessage());
            ex.printStackTrace();
            return Optional.empty();
        }
    }

    // ===== Sidebar DTO mapper =====
    private final RowMapper<ConversationSidebarDTO> sidebarMapper = (rs, rowNum) -> {
        ConversationSidebarDTO dto = new ConversationSidebarDTO();

        dto.setConversationId(rs.getInt("conversationId"));

        int otherId = rs.getInt("otherUserId");
        dto.setOtherUserId(rs.wasNull() ? null : otherId);

        dto.setTitle(rs.getString("title"));
        dto.setAvatarUrl(rs.getString("avatarUrl"));
        dto.setLastMessagePreview(rs.getString("lastMessagePreview"));

        Timestamp ts = rs.getTimestamp("lastMessageAt");
        dto.setLastMessageAt(ts != null ? ts.toLocalDateTime() : null);

        dto.setUnreadCount(rs.getInt("unreadCount"));

        return dto;
    };

    public List<ConversationSidebarDTO> findSidebarByUserId(Integer currentUserId) {
        String sql = """
            SELECT
                c.ConversationID AS conversationId,
                uOther.UserID AS otherUserId,
                uOther.FullName AS title,
                uOther.Image AS avatarUrl,  -- Đảm bảo lấy cột Image (hoặc AvatarUrl) đúng
                lastMsg.CreatedAt AS lastMessageAt,
                CASE
                    WHEN lastMsg.Content IS NOT NULL AND LTRIM(RTRIM(lastMsg.Content)) <> '' THEN lastMsg.Content
                    WHEN lastMsg.media_url IS NOT NULL AND lastMsg.media_type = 2 THEN '[Video]'
                    WHEN lastMsg.media_url IS NOT NULL THEN '[Image]'
                    ELSE ''
                END AS lastMessagePreview,
                ISNULL(unread.unreadCount, 0) AS unreadCount
            FROM Conversations c
            JOIN ConversationParticipants me ON me.ConversationID = c.ConversationID AND me.UserID = ?
            JOIN ConversationParticipants otherP ON otherP.ConversationID = c.ConversationID AND otherP.UserID <> ?
            LEFT JOIN Users uOther ON uOther.UserID = otherP.UserID
            OUTER APPLY (
                SELECT TOP 1 m.*
                FROM Messages m
                WHERE m.ConversationID = c.ConversationID
                ORDER BY m.CreatedAt DESC
            ) lastMsg
            OUTER APPLY (
                SELECT COUNT(1) AS unreadCount
                FROM Messages m
                WHERE m.ConversationID = c.ConversationID AND m.IsRead = 0 AND m.SenderID <> ?
            ) unread
            ORDER BY COALESCE(lastMsg.CreatedAt, c.CreatedAt) DESC
        """;

        try {
            return jdbcTemplate.query(sql, sidebarMapper, currentUserId, currentUserId, currentUserId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationRepository] findSidebarByUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }
}
