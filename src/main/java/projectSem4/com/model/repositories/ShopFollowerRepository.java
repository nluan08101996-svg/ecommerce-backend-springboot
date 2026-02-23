package projectSem4.com.model.repositories;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.ShopFollowers;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class ShopFollowerRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@PostConstruct
	public void logSingletonInstance() {
		System.out.println("✅ ShopFollowerRepository initialized. hashCode: " + System.identityHashCode(this));
	}

	// RowMapper cho ShopFollowers
	private final RowMapper<ShopFollowers> rowMapper = new RowMapper<ShopFollowers>() {
		@Override
		public ShopFollowers mapRow(ResultSet rs, int rowNum) throws SQLException {
			ShopFollowers f = new ShopFollowers();

			f.setFollowId(rs.getInt("FollowID"));
			f.setShopId(rs.getInt("ShopID"));
			f.setUserId(rs.getInt("UserID"));

			// Status có thể NULL
			Object st = rs.getObject("Status");
			f.setStatus(st == null ? null : rs.getInt("Status"));

			Timestamp c = rs.getTimestamp("CreatedAt");
			Timestamp u = rs.getTimestamp("UpdatedAt");

			f.setCreatedAt(c != null ? c.toLocalDateTime() : null);
			f.setUpdatedAt(u != null ? u.toLocalDateTime() : null);

			return f;
		}
	};

	/**
	 * ✅ Find 1 record theo shop + user (ưu tiên bản ghi mới nhất) Table:
	 * ShopFollowers(FollowID, ShopID, UserID, Status, CreatedAt, UpdatedAt)
	 */
	public ShopFollowers findByShopIdAndUserId(int shopId, int userId) {
		try {
			String sql = """
					    SELECT TOP 1 *
					    FROM ShopFollowers
					    WHERE ShopID = ? AND UserID = ?
					    ORDER BY CreatedAt DESC
					""";
			List<ShopFollowers> list = jdbcTemplate.query(sql, rowMapper, shopId, userId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("❌ findByShopIdAndUserId error: " + e.getMessage());
			return null;
		}
	}

	/** ✅ Create follow record (status default 1) */
	public Integer create(ShopFollowers f) {
		final String sql = """
				    INSERT INTO ShopFollowers (ShopID, UserID, Status, CreatedAt, UpdatedAt)
				    VALUES (?, ?, ?, ?, ?)
				""";
		try {
			LocalDateTime now = LocalDateTime.now();
			LocalDateTime created = (f.getCreatedAt() == null) ? now : f.getCreatedAt();
			LocalDateTime updated = (f.getUpdatedAt() == null) ? now : f.getUpdatedAt();
			Integer status = (f.getStatus() == null) ? 1 : f.getStatus();

			KeyHolder kh = new GeneratedKeyHolder();
			int affected = jdbcTemplate.update(conn -> {
				PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
				ps.setInt(1, f.getShopId());
				ps.setInt(2, f.getUserId());
				ps.setInt(3, status);
				ps.setTimestamp(4, Timestamp.valueOf(created));
				ps.setTimestamp(5, Timestamp.valueOf(updated));
				return ps;
			}, kh);

			if (affected > 0 && kh.getKey() != null) {
				Integer id = kh.getKey().intValue();
				f.setFollowId(id);
				f.setStatus(status);
				f.setCreatedAt(created);
				f.setUpdatedAt(updated);
				return id;
			}
			return null;
		} catch (Exception e) {
			System.err.println("❌ create ShopFollowers error: " + e.getMessage());
			return null;
		}
	}

	/** ✅ Update status (follow/unfollow) */
	public int updateStatus(int followId, int status) {
		try {
			String sql = """
					    UPDATE ShopFollowers
					    SET Status = ?, UpdatedAt = ?
					    WHERE FollowID = ?
					""";
			return jdbcTemplate.update(sql, status, Timestamp.valueOf(LocalDateTime.now()), followId);
		} catch (Exception e) {
			System.err.println("❌ updateStatus error: " + e.getMessage());
			return 0;
		}
	}

	/** ✅ Soft follow: nếu đã có record thì set Status=1, chưa có thì INSERT */
	public int follow(int shopId, int userId) {
		try {
			ShopFollowers existing = findByShopIdAndUserId(shopId, userId);
			if (existing == null) {
				ShopFollowers f = new ShopFollowers();
				f.setShopId(shopId);
				f.setUserId(userId);
				f.setStatus(1);
				return create(f) != null ? 1 : 0;
			}
			return updateStatus(existing.getFollowId(), 1);
		} catch (Exception e) {
			System.err.println("❌ follow error: " + e.getMessage());
			return 0;
		}
	}

	/** ✅ Soft unfollow: set Status=0 (không xoá để giữ lịch sử) */
	public int unfollow(int shopId, int userId) {
		try {
			ShopFollowers existing = findByShopIdAndUserId(shopId, userId);
			if (existing == null)
				return 0;
			return updateStatus(existing.getFollowId(), 0);
		} catch (Exception e) {
			System.err.println("❌ unfollow error: " + e.getMessage());
			return 0;
		}
	}

	/** ✅ Check user có đang follow shop không */
	public boolean isFollowing(int shopId, int userId) {
		try {
			String sql = """
					    SELECT COUNT(*)
					    FROM ShopFollowers
					    WHERE ShopID = ? AND UserID = ? AND ISNULL(Status,1) = 1
					""";
			Integer n = jdbcTemplate.queryForObject(sql, Integer.class, shopId, userId);
			return n != null && n > 0;
		} catch (Exception e) {
			System.err.println("❌ isFollowing error: " + e.getMessage());
			return false;
		}
	}

	/** ✅ Count follower của shop (chỉ status=1) */
	public int countFollowersByShop(int shopId) {
		try {
			String sql = """
					    SELECT COUNT(*)
					    FROM ShopFollowers
					    WHERE ShopID = ? AND ISNULL(Status,1) = 1
					""";
			Integer n = jdbcTemplate.queryForObject(sql, Integer.class, shopId);
			return n == null ? 0 : n;
		} catch (Exception e) {
			System.err.println("❌ countFollowersByShop error: " + e.getMessage());
			return 0;
		}
	}

	/** ✅ Lấy danh sách follower userId theo shop (phân trang) */
	public List<Integer> findFollowerUserIdsByShopPaged(int shopId, int page, int size) {
		try {
			int safeSize = Math.max(1, Math.min(size, 200));
			int offset = Math.max(0, (Math.max(1, page) - 1) * safeSize);

			String sql = """
					    SELECT UserID
					    FROM ShopFollowers
					    WHERE ShopID = ? AND ISNULL(Status,1) = 1
					    ORDER BY CreatedAt DESC
					    OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
					""";
			return jdbcTemplate.query(sql, (rs, i) -> rs.getInt("UserID"), shopId, offset, safeSize);
		} catch (Exception e) {
			System.err.println("❌ findFollowerUserIdsByShopPaged error: " + e.getMessage());
			return List.of();
		}
	}

	/** (Tuỳ chọn) ✅ hard delete theo followId */
	public int deleteById(int followId) {
		try {
			return jdbcTemplate.update("DELETE FROM ShopFollowers WHERE FollowID = ?", followId);
		} catch (Exception e) {
			System.err.println("❌ deleteById error: " + e.getMessage());
			return 0;
		}
	}
}
