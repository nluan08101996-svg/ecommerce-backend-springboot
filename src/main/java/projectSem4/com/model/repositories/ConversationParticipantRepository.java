package projectSem4.com.model.repositories;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.ConversationParticipant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class ConversationParticipantRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void logSingletonInstance() {
        System.out.println("✅ ConversationParticipantRepository initialized. hashCode: " + System.identityHashCode(this));
    }

    private RowMapper<ConversationParticipant> rowMapper = new RowMapper<ConversationParticipant>() {
        @Override
        public ConversationParticipant mapRow(ResultSet rs, int rowNum) throws SQLException {
            ConversationParticipant p = new ConversationParticipant();
            p.setId(rs.getInt("ID"));
            p.setConversationId(rs.getInt("ConversationID"));
            int userId = rs.getInt("UserID");
            p.setUserId(rs.wasNull() ? null : userId);
            p.setRole(rs.getString("Role"));
            return p;
        }
    };

    /* ================== CRUD & Query ================== */

    public ConversationParticipant insert(ConversationParticipant p) {
        String sql = """
                INSERT INTO ConversationParticipants (ConversationID, UserID, Role)
                VALUES (?, ?, ?)
                """;
        try {
            jdbcTemplate.update(sql,
                    p.getConversationId(),
                    p.getUserId(),
                    p.getRole());
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationParticipantRepository] insert error: " + ex.getMessage());
            ex.printStackTrace();
        }
        return p;
    }

    public List<ConversationParticipant> findByConversationId(Integer conversationId) {
        String sql = "SELECT * FROM ConversationParticipants WHERE ConversationID = ?";
        try {
            return jdbcTemplate.query(sql, rowMapper, conversationId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationParticipantRepository] findByConversationId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public Optional<ConversationParticipant> findByConversationIdAndUserId(Integer conversationId, Integer userId) {
        String sql = "SELECT * FROM ConversationParticipants WHERE ConversationID = ? AND UserID = ?";
        try {
            List<ConversationParticipant> list = jdbcTemplate.query(sql, rowMapper, conversationId, userId);
            return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationParticipantRepository] findByConversationIdAndUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return Optional.empty();
        }
    }

    public boolean existsByConversationIdAndUserId(Integer conversationId, Integer userId) {
        String sql = "SELECT COUNT(*) FROM ConversationParticipants WHERE ConversationID = ? AND UserID = ?";
        try {
            Integer count = jdbcTemplate.queryForObject(sql, Integer.class, conversationId, userId);
            return count != null && count > 0;
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationParticipantRepository] existsByConversationIdAndUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return false;
        }
    }

    public List<ConversationParticipant> findByUserId(Integer userId) {
        String sql = "SELECT * FROM ConversationParticipants WHERE UserID = ?";
        try {
            return jdbcTemplate.query(sql, rowMapper, userId);
        } catch (DataAccessException ex) {
            System.err.println("❌ [ConversationParticipantRepository] findByUserId error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }
}
