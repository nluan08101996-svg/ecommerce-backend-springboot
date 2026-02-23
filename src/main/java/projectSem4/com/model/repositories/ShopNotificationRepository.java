package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.ShopNotification;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class ShopNotificationRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final RowMapper<ShopNotification> rowMapper = (rs, rowNum) -> {
		ShopNotification n = new ShopNotification();
		n.setNotificationId(rs.getInt("NotificationID"));
		n.setShopId(rs.getInt("ShopID"));
		n.setTitle(rs.getString("Title"));
		n.setMessage(rs.getString("Message"));
		n.setType(rs.getInt("Type"));
		n.setRedirectUrl(rs.getString("RedirectUrl"));
		n.setIsRead(rs.getInt("IsRead"));
		Timestamp cAt = rs.getTimestamp("CreatedAt");
		n.setCreatedAt(cAt != null ? cAt.toLocalDateTime() : null);
		return n;
	};

	/* ========================= CREATE ========================= */

	/**
	 * Thêm thông báo (snapshot) và trả về ID. Nếu CreatedAt null → SYSDATETIME().
	 */
	public Integer createReturningId(ShopNotification n) {
		try {
			boolean hasCreatedAt = n.getCreatedAt() != null;

			String sqlWithTime = """
					INSERT INTO ShopNotifications
					(ShopID, Title, Message, Type, RedirectUrl, IsRead, CreatedAt)
					VALUES (?, ?, ?, ?, ?, ?, ?)
					""";
			String sqlNoTime = """
					INSERT INTO ShopNotifications
					(ShopID, Title, Message, Type, RedirectUrl, IsRead, CreatedAt)
					VALUES (?, ?, ?, ?, ?, ?, SYSDATETIME())
					""";

			KeyHolder kh = new GeneratedKeyHolder();
			int rows;

			if (hasCreatedAt) {
				rows = jdbcTemplate.update(con -> {
					PreparedStatement ps = con.prepareStatement(sqlWithTime, Statement.RETURN_GENERATED_KEYS);
					int i = 1;
					ps.setInt(i++, n.getShopId());
					ps.setString(i++, n.getTitle());
					ps.setString(i++, n.getMessage());
					ps.setInt(i++, n.getType());
					ps.setString(i++, n.getRedirectUrl());
					ps.setInt(i++, n.getIsRead());
					ps.setTimestamp(i++, Timestamp.valueOf(n.getCreatedAt()));
					return ps;
				}, kh);
			} else {
				rows = jdbcTemplate.update(con -> {
					PreparedStatement ps = con.prepareStatement(sqlNoTime, Statement.RETURN_GENERATED_KEYS);
					int i = 1;
					ps.setInt(i++, n.getShopId());
					ps.setString(i++, n.getTitle());
					ps.setString(i++, n.getMessage());
					ps.setInt(i++, n.getType());
					ps.setString(i++, n.getRedirectUrl());
					ps.setInt(i++, n.getIsRead());
					return ps;
				}, kh);
			}

			if (rows > 0 && kh.getKey() != null) {
				Integer id = kh.getKey().intValue();
				n.setNotificationId(id);
				if (n.getCreatedAt() == null) {
					n.setCreatedAt(LocalDateTime.now()); // best-effort
				}
				return id;
			}
			return null;
		} catch (Exception e) {
			System.err.println("Lỗi createReturningId ShopNotification: " + e.getMessage());
			return null;
		}
	}

	/* ========================= UPDATE ========================= */

	public String markRead(int notificationId, boolean read) {
		try {
			String sql = "UPDATE ShopNotifications SET IsRead=? WHERE NotificationID=?";
			int rows = jdbcTemplate.update(sql, read, notificationId);
			return rows > 0 ? "Cập nhật trạng thái đọc thành công!" : "Cập nhật trạng thái đọc thất bại!";
		} catch (Exception e) {
			System.err.println("Lỗi markRead: " + e.getMessage());
			return "Lỗi hệ thống khi cập nhật trạng thái đọc!";
		}
	}

	/* ========================= DELETE ========================= */

	public String deleteById(int notificationId) {
		try {
			String sql = "DELETE FROM ShopNotifications WHERE NotificationID=?";
			int rows = jdbcTemplate.update(sql, notificationId);
			return rows > 0 ? "Xóa thông báo thành công!" : "Xóa thông báo thất bại!";
		} catch (Exception e) {
			System.err.println("Lỗi deleteById: " + e.getMessage());
			return "Lỗi hệ thống khi xóa thông báo!";
		}
	}

	/* ========================== READ ========================== */

	public ShopNotification findById(int notificationId) {
		try {
			String sql = "SELECT * FROM ShopNotifications WHERE NotificationID=?";
			List<ShopNotification> list = jdbcTemplate.query(sql, rowMapper, notificationId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Lỗi findById: " + e.getMessage());
			return null;
		}
	}

	public List<ShopNotification> findAll() {
		try {
			String sql = "SELECT * FROM ShopNotifications ORDER BY NotificationID DESC";
			return jdbcTemplate.query(sql, rowMapper);
		} catch (Exception e) {
			System.err.println("Lỗi findAll: " + e.getMessage());
			return List.of();
		}
	}

	public List<ShopNotification> findByShop(int shopId) {
		try {
			String sql = "SELECT * FROM ShopNotifications WHERE ShopID=? ORDER BY NotificationID DESC";
			return jdbcTemplate.query(sql, rowMapper, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi findByShop: " + e.getMessage());
			return List.of();
		}
	}

	public List<ShopNotification> findUnreadByShop(int shopId) {
		try {
			String sql = "SELECT * FROM ShopNotifications WHERE ShopID=? AND IsRead=0 ORDER BY NotificationID DESC";
			return jdbcTemplate.query(sql, rowMapper, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi findUnreadByShop: " + e.getMessage());
			return List.of();
		}
	}

}
