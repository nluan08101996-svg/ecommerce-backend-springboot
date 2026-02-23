package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import jakarta.annotation.PostConstruct;
import projectSem4.com.model.entities.User;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Repository
public class UserRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@PostConstruct
	public void logSingletonInstance() {
		System.out.println("✅ UserRepository initialized. hashCode: " + System.identityHashCode(this));
	}

	// RowMapper cho User
	private RowMapper<User> rowMapperForUser = new RowMapper<User>() {
		@Override
		public User mapRow(ResultSet rs, int rowNum) throws SQLException {
			Integer userId = rs.getInt("UserID");
			String roleId = rs.getString("RoleID");
			String fullName = rs.getString("FullName");
			String email = rs.getString("Email");
			String passwordHash = rs.getString("PasswordHash");
			String addresses = rs.getString("Addresses");
			String phoneNumber = rs.getString("PhoneNumber");
			Integer status = rs.getInt("Status");
			String image = rs.getString("Image");
			LocalDateTime createdAt = rs.getTimestamp("CreatedAt").toLocalDateTime();
			LocalDateTime updatedAt = rs.getTimestamp("UpdatedAt").toLocalDateTime();

			// Map dữ liệu và tạo đối tượng User
			return new User(userId, roleId, fullName, email, passwordHash, addresses, phoneNumber, status, image,
					createdAt, updatedAt);
		}
	};

	// Tạo một người dùng mới
	public String createUser(User user) {
		if(user.getFullName() == null) {
			 String randomName = "User" + UUID.randomUUID().toString().substring(0, 8);
			    user.setFullName(randomName);
		}
		try {
			String sql = "INSERT INTO Users (RoleID, FullName, Email, PasswordHash, Addresses, PhoneNumber, Status, Image, CreatedAt, UpdatedAt) "
					+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
			int rows = jdbcTemplate.update(sql, user.getRoleId(), user.getFullName(), user.getEmail(),
					user.getPasswordHash(), user.getAddresses(), user.getPhoneNumber(), user.getStatus(),
					user.getImage(), user.getCreatedAt(), user.getUpdatedAt());
			return rows > 0 ? "User created successfully!" : "User creation failed!";
		} catch (Exception e) {
			e.printStackTrace();
			return "Error while creating user: " + e.getMessage();
		}
	}

	// Tìm người dùng theo email (username)
	public User findByEmail(String email) {
		try {
			String sql = "SELECT * FROM Users WHERE Email = ?";
			List<User> User = jdbcTemplate.query(sql, rowMapperForUser, email);
			return User.isEmpty() ? null : User.get(0);
		} catch (Exception e) {
			e.printStackTrace();
			
			
			return null;
		}
	}

	// Tìm người dùng theo ID
	public User findById(int userId) {
		try {
			String sql = "SELECT * FROM Users WHERE UserID = ?";
			List<User> User = jdbcTemplate.query(sql, rowMapperForUser, userId);
			return User.isEmpty() ? null : User.get(0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// UserRepository.java

	public String updateUser(User user) {
		try {
			String sql = "UPDATE Users SET RoleID = ?, FullName = ?, Email = ?, PasswordHash = ?, Addresses = ?, PhoneNumber = ?, [Status] = ?, [Image] = ?, UpdatedAt = ? "
					+ "WHERE UserID = ?";
			int rows = jdbcTemplate.update(sql, user.getRoleId(), user.getFullName(), user.getEmail(),
					user.getPasswordHash(), user.getAddresses(), user.getPhoneNumber(), user.getStatus(),
					user.getImage(), user.getUpdatedAt(), user.getUserId());
			return rows > 0 ? "User updated successfully!" : "User update failed!";
		} catch (Exception e) {
			e.printStackTrace();
			return "Error while updating user: " + e.getMessage();
		}
	}

	public int updateImage(int userId, String image) {
		String sql = "UPDATE Users SET [Image] = ?, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		return jdbcTemplate.update(sql, image, userId);
	}

	// Xóa người dùng theo ID
	public String deleteUser(int userId) {
		try {
			String sql = "DELETE FROM User WHERE UserID = ?";
			int rows = jdbcTemplate.update(sql, userId);
			return rows > 0 ? "Users deleted successfully!" : "User deletion failed!";
		} catch (Exception e) {
			e.printStackTrace();
			return "Error while deleting user: " + e.getMessage();
		}
	}

	// Lấy tất cả người dùng
	public List<User> findAll() {
		try {
			String sql = "SELECT * FROM Users";
			return jdbcTemplate.query(sql, rowMapperForUser);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// Tìm người dùng theo tên (hoặc email nếu dùng email làm username)
	public User findByUsername(String username) {
		String sql = "SELECT * FROM Users WHERE Email = ?"; // Sử dụng email thay vì username nếu bạn dùng email
		List<User> User = jdbcTemplate.query(sql, rowMapperForUser, username);
		return User.isEmpty() ? null : User.get(0);
	}

	// Tìm kiếm người dùng theo tên
	public List<User> searchUserByName(String keyword) {
		try {
			String sql = "SELECT * FROM Users WHERE FullName LIKE ?";
			return jdbcTemplate.query(sql, rowMapperForUser, "%" + keyword + "%");
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// Tìm người dùng theo trang và số lượng
	public List<User> findAllPaged(int page, int size) {
		try {
			int offset = (page - 1) * size;
			String sql = "SELECT * FROM Users ORDER BY UserID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
			return jdbcTemplate.query(sql, rowMapperForUser, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	// Đếm tổng số người dùng
	public int getTotalUser() {
		try {
			String sql = "SELECT COUNT(*) FROM Users";
			return jdbcTemplate.queryForObject(sql, Integer.class);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public boolean existsByEmail(String email) {
		String sql = "SELECT COUNT(1) FROM Users WHERE Email = ?";
		Integer c = jdbcTemplate.queryForObject(sql, Integer.class, email);
		return c != null && c > 0;
	}

	// Lấy danh sách theo role + keyword + phân trang
	public List<User> findByRolePaged(String roleId, String keyword, int page, int size) {
		int offset = (page - 1) * size;
		StringBuilder sql = new StringBuilder("SELECT * FROM Users WHERE RoleID LIKE ?"); // Sử dụng = thay vì LIKE để
																							// tìm
																							// chính xác

		Object[] params;
		if (keyword != null && !keyword.isBlank()) {
			// Nếu có keyword, thêm điều kiện tìm kiếm cho FullName, Email, PhoneNumber
			sql.append(" AND (FullName LIKE ? OR Email LIKE ? OR PhoneNumber LIKE ?)");
			String kw = "%" + keyword.trim() + "%"; // Tạo từ khóa tìm kiếm
			params = new Object[] { roleId, kw, kw, kw, offset, size };
		} else {
			// Nếu không có keyword, chỉ tìm theo RoleID
			params = new Object[] { roleId, offset, size };
		}

		// Thực thi truy vấn với mảng tham số được truyền vào
		return jdbcTemplate.query(sql.append(" ORDER BY UserID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY").toString(),
				rowMapperForUser, params);
	}

	public int countByRole(String roleId, String keyword) {
		StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM Users WHERE RoleID = ?");
		if (keyword != null && !keyword.isBlank()) {
			String kw = "%" + keyword.trim() + "%";
			return jdbcTemplate.queryForObject(
					sql.append(" AND (FullName LIKE ? OR Email LIKE ? OR PhoneNumber LIKE ?)").toString(),
					Integer.class, roleId, kw, kw, kw);
		} else {
			return jdbcTemplate.queryForObject(sql.toString(), Integer.class, roleId);
		}
	}

	// Khóa/Mở khóa: nếu Status=1 -> 0; 0 -> 1

	public int updatePassword(int userId, String passwordHash) {
		String sql = "UPDATE Users SET PasswordHash = ?, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		return jdbcTemplate.update(sql, passwordHash, userId);
	}

	public int updatePhone(int userId, String phone) {
		String sql = "UPDATE Users SET PhoneNumber = ?, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		return jdbcTemplate.update(sql, phone, userId);
	}

	public int updateAddressShop(User user) {
		String sql = "UPDATE Users SET Addresses = ?, UpdatedAt = SYSUTCDATETIME(), PhoneNumber = ? , RoleID = ? WHERE UserID = ?";
		try {
			return jdbcTemplate.update(sql, user.getAddresses(), user.getPhoneNumber(), user.getRoleId(),
					user.getUserId());
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}

	}

	public void updatePasswordHash(Integer userId, String newHash) {
		String sql = "UPDATE dbo.Users SET PasswordHash = ?, UpdatedAt = SYSDATETIME() WHERE UserID = ?";
		jdbcTemplate.update(sql, newHash, userId);
	}

	public int updateAddressCus(User user) {
		String sql = "UPDATE Users SET Addresses = ?, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		try {
			return jdbcTemplate.update(sql, user.getAddresses(), user.getUserId());
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}

	}

	// Lấy tên hiển thị (FullName) của user theo ID
	public String findUsernameById(Integer userId) {
		try {
			String sql = "SELECT FullName FROM Users WHERE UserID = ?";
			return jdbcTemplate.queryForObject(sql, String.class, userId);
		} catch (Exception e) {
			// Nếu không có FullName, fallback sang Email hoặc trả về null
			try {
				String sql = "SELECT Email FROM Users WHERE UserID = ?";
				String email = jdbcTemplate.queryForObject(sql, String.class, userId);
				if (email != null && email.contains("@")) {
					return email.substring(0, email.indexOf("@"));
				}
			} catch (Exception ignored) {
			}
			return null;
		}
	}

	// Đếm tổng số người dùng đang hoạt động
    public Long countActiveUsers() {
    	try {

            String sql = "SELECT COUNT(*) FROM Users WHERE Status = 1";
            return jdbcTemplate.queryForObject(sql, Long.class);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return null;
		}
    	
    }
    
    // Đếm người dùng mới
    public Long countNewUsers(LocalDateTime startDate) {
    	try {
    		 String sql = "SELECT COUNT(*) FROM Users WHERE CreatedAt >= ?";
    	      return jdbcTemplate.queryForObject(sql, Long.class, startDate);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
			// TODO: handle exception
		}
    	
       
    }
    
    // Đếm theo role
    public Long countByRole(String roleName) {
    	try {
    		String sql = """
    	            SELECT COUNT(*) 
    	            FROM Users
    	            CROSS APPLY OPENJSON(Roles) AS j
    	            WHERE j.value = ? AND Status = 1
    	        """;

    	        return jdbcTemplate.queryForObject(sql, Long.class, roleName);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
        
    }

	public List<User> getAllBuyers(String roleId, int page, int size) {
		try {
			int offset = (page - 1) * size;

			// Câu truy vấn dùng LIKE để tìm 'BUYER' trong RoleID
			String sql = "SELECT * FROM Users WHERE RoleID LIKE '%BUYER%' AND Status = 1"; // Lọc ra những người có
																							// RoleID chứa 'BUYER'

			// Thêm phân trang vào câu lệnh SQL
			sql += " ORDER BY UserID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

			// Truy vấn dữ liệu từ cơ sở dữ liệu
			return jdbcTemplate.query(sql, rowMapperForUser, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public int lockUserAccount(int userId) {
		String sql = "UPDATE Users SET Status = 3, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		try {
			return jdbcTemplate.update(sql, userId);
		} catch (Exception e) {
			e.printStackTrace();
			return 0; // Nếu xảy ra lỗi, trả về 0
		}
	}

	public int updateStatus(int userId, int status) {
		String sql = "UPDATE Users SET Status = ?, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		return jdbcTemplate.update(sql, status, userId);
	}

	public void toggleStatus(int userId) {
		String sql = "UPDATE Users SET Status = CASE WHEN Status = 1 THEN 2 WHEN Status = 2 THEN 3 WHEN Status = 3 THEN 1 END, UpdatedAt = SYSUTCDATETIME() WHERE UserID = ?";
		jdbcTemplate.update(sql, userId);
	}

	public List<User> getAllSellers(String roleId, int page, int size) {
		try {
			int offset = (page - 1) * size;

			// Câu lệnh SQL để lấy Sellers với điều kiện không phải ADMIN
			String sql = "SELECT * FROM Users WHERE RoleID LIKE '%SELLER%' AND Status = 1 AND RoleID NOT LIKE '%ADMIN%'";

			// Thêm phân trang vào câu lệnh SQL
			sql += " ORDER BY UserID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

			// Truy vấn dữ liệu từ cơ sở dữ liệu
			return jdbcTemplate.query(sql, rowMapperForUser, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public List<User> findAllById(List<Integer> ids) {
		String sql = "SELECT * FROM Users WHERE UserID IN (?)";
		// Chuyển danh sách ids thành chuỗi dấu phẩy cho câu lệnh SQL
		String inSql = String.join(",", Collections.nCopies(ids.size(), "?"));
		sql = "SELECT * FROM Users WHERE UserID IN (" + inSql + ")";

		try {
			return jdbcTemplate.query(sql, rowMapperForUser, ids.toArray());
		} catch (Exception e) {
			e.printStackTrace();
			return Collections.emptyList();
		}
	}

	public Integer findAnyAdminId() {
		// ✅ RoleID trong bảng Users của bạn đang là chuỗi: ADMIN / BUYER / SELLER /
		// BUYER,SELLER...
		String sql = """
				    SELECT TOP 1 UserID
				    FROM Users
				    WHERE (RoleID = 'ADMIN' OR RoleID LIKE '%ADMIN%')
				      AND (Status IS NULL OR Status = 1)
				    ORDER BY UserID ASC
				""";
		try {
			return jdbcTemplate.queryForObject(sql, Integer.class);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}
}