package projectSem4.com.model.repositories;

import java.awt.Window.Type;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.Null;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.modelViews.CouponClientView;
import projectSem4.com.model.modelViews.ShopView;

@Repository
public class ShopRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@PostConstruct
	public void logSingletonInstance() {
		System.out.println("✅ ShopRepository initialized. hashCode: " + System.identityHashCode(this));
	}

	// RowMapper cho Shop
	private RowMapper<Shop> rowMapperForShop = new RowMapper<Shop>() {
		@Override
		public Shop mapRow(ResultSet rs, int rowNum) throws SQLException {
			Integer shopID = rs.getInt("ShopID");
			Integer userID = rs.getInt("UserID");
			String shopName = rs.getString("ShopName");
			String description = rs.getString("Description");
			String logo = rs.getString("LogoURL");
			Double rating = rs.getDouble("Rating");
			Integer status = rs.getInt("Status");

			Timestamp c = rs.getTimestamp("CreatedAt");
			Timestamp u = rs.getTimestamp("UpdatedAt");
			LocalDateTime createdAt = (c != null) ? c.toLocalDateTime() : null;
			LocalDateTime updatedAt = (u != null) ? u.toLocalDateTime() : null;

			return new Shop(shopID, userID, shopName, description, logo, rating, status, createdAt, updatedAt);
		}
	};

	// Tạo một Shop mới
	public Map<String, Object> createShop(Shop shop) {
		Map<String, Object> a = new HashMap<>();
		try {
			String sql = "INSERT INTO Shops (UserID, ShopName, Description, CreatedAt, UpdatedAt) VALUES (?, ?, ?, ?, ?)";
			int rows = jdbcTemplate.update(sql, shop.getUserId(), shop.getShopName(), shop.getDescription(),
					Timestamp.valueOf(shop.getCreatedAt()), Timestamp.valueOf(shop.getUpdatedAt()));

			if (rows > 0) {
				a.put("message", "Shop registration successful!");
				a.put("rows", rows);
			} else {
				a.put("message", "Shop registration failed!");
				a.put("rows", rows);
			}
		} catch (Exception e) {
			e.printStackTrace();
			a.put("message", "Shop registration failed!");
			a.put("rows", 0);
		}
		return a;
	}

	// Tìm Shop theo tên
//	public Categories findByName(String ShopName) {
//		try {
//			String sql = "SELECT * FROM Categories WHERE ShopName = ?";
//			List<Categories> categories = jdbcTemplate.query(sql, rowMapperForShop, ShopName);
//			return categories.isEmpty() ? null : categories.get(0);
//		} catch (Exception e) {
//			e.printStackTrace();
//			return null;
//		}
//	}

	

	// Cập nhật thông tin Shop
	public int updateShop(Shop shop) {
		try {
			String sql = "UPDATE Shops SET ShopName = ?, Description = ?, UpdatedAt = ? WHERE ShopID = ? AND UserID = ?";
			return jdbcTemplate.update(sql, shop.getShopName(), shop.getDescription(),
					Timestamp.valueOf(shop.getUpdatedAt()), shop.getShopId(), shop.getUserId());
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// ✅ NEW: Update logo (LogoURL)
	public int updateLogo(int shopId, int userId, String logoUrl, LocalDateTime updatedAt) {
		try {
			String sql = "UPDATE Shops SET LogoURL = ?, UpdatedAt = ? WHERE ShopID = ? AND UserID = ?";
			return jdbcTemplate.update(sql, logoUrl, Timestamp.valueOf(updatedAt), shopId, userId);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	// Xóa Shop theo ID
	public String deleteShop(int shopId) {
		try {
			String sql = "UPDATE Shops SET Status = ? WHERE ShopID = ?";
			int rows = jdbcTemplate.update(sql, 4, shopId);
			return rows > 0 ? "Shop deleted successfully!" : "Deleting the shop failed!";
		} catch (Exception e) {
			e.printStackTrace();
			return "Error when deleting Shop : " + e.getMessage();
		}
	}

	public List<Shop> findAllShops() {
		try {
			String sql = "SELECT * FROM Shops ORDER BY ShopID DESC";
			return jdbcTemplate.query(sql, rowMapperForShop);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả cửa hàng: " + e.getMessage());
			return List.of();
		}
	}

	// Tìm Shop theo trang và số lượng
	public List<Shop> findAllPaged(int page, int size) {
		try {
			int offset = (page - 1) * size;
			String sql = "SELECT * FROM Shops ORDER BY ShopID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
			return jdbcTemplate.query(sql, rowMapperForShop, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return List.of();
		}
	}

	// Tìm kiếm Shop fillter
	public Map<String, Object> searchAndPagi(int page, int size, String keyword, Double minRating, Integer status,
			String sortBy) {
		Map<String, Object> res = new HashMap<>();
		try {
			SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate).withProcedureName("GetFilteredShops")
					.declareParameters(new SqlParameter("PageIndex", Types.INTEGER),
							new SqlParameter("PageSize", Types.INTEGER), new SqlParameter("Search", Types.NVARCHAR),
							new SqlParameter("Status", Types.INTEGER), new SqlParameter("SortBy", Types.NVARCHAR),
							new SqlParameter("MinRating", Types.DECIMAL),
							new SqlOutParameter("TotalRows", Types.INTEGER),
							new SqlOutParameter("TotalPages", Types.INTEGER))
					.returningResultSet("shops", (rs, row) -> {
						ShopView a = new ShopView();
						a.setShopId(rs.getInt("ShopID"));
						a.setShopName(rs.getString("ShopName"));
						a.setFullName(rs.getNString("OwnerName"));
						a.setRating(rs.getDouble("Rating"));
						a.setStatus(rs.getInt("Status"));
						a.setLogo(rs.getString("LogoURL"));
						a.setEmail(rs.getString("Email"));
						a.setPhone(rs.getString("phone"));
						a.setTotalProducts(rs.getInt("TotalProducts"));

						Timestamp created = rs.getTimestamp("CreatedAt");
						if (created != null)
							a.setCreatedAt(created.toLocalDateTime());

						a.setTotalRevenue(rs.getBigDecimal("TotalRevenue"));
						return a;
					});
			
			status = status == 5 ? null : status;
			MapSqlParameterSource params = new MapSqlParameterSource().addValue("PageIndex", page)
					.addValue("PageSize", size)
					.addValue("Search", keyword)
					.addValue("Status", status)
					.addValue("SortBy", sortBy).addValue("MinRating", minRating);

			Map<String, Object> result = call.execute(params);

			List<ShopView> shops = (List<ShopView>) result.get("shops");
			Integer totalRows = (Integer) result.get("TotalRows");
			Integer totalPages = (Integer) result.get("TotalPages");

			res.put("shops", shops);
			res.put("totalRows", totalRows);
			res.put("totalPages", totalPages);
			res.put("page", page);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		return res;
	}

	// Lấy cửa hàng theo ID
	public ShopView findById(int shopId) {
		try {
			String sql = "SELECT " + " s.ShopID AS shopId," + " s.ShopName AS shopName," + " s.LogoURL AS logo,"
					+ " s.Description AS description," + " s.Rating AS rating," + " s.UpdatedAt AS updatedAt,"
					+ " u.Email AS email," + " u.Addresses AS address," + " u.Image AS image," + " s.Status AS status,"
					+ " s.CreatedAt AS createdAt," + " u.UserID AS userId," + " u.FullName AS fullName,"
					+ " u.PhoneNumber AS phone" + " FROM Shops AS s" + " JOIN Users AS u ON s.UserID = u.UserID"
					+ " WHERE s.ShopID = ?";

			List<ShopView> list = jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(ShopView.class), shopId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Error finding store ID=" + shopId + ": " + e.getMessage());
			return null;
		}
	}

	// Lấy cửa hàng theo userId
	public ShopView findByUserId(int userId) {
		try {
			String sql = "SELECT " + " s.ShopID AS shopId," + " s.ShopName AS shopName," + " s.LogoURL AS logo,"
					+ " s.Description AS description," + " s.Rating AS rating," + " s.UpdatedAt AS updatedAt,"
					+ " u.Email AS email," + " u.Addresses AS address," + " u.Image AS image," + " s.Status AS status,"
					+ " s.CreatedAt AS createdAt," + " u.UserID AS userId," + " u.FullName AS fullName,"
					+ " u.PhoneNumber AS phone" + " FROM Shops AS s" + " JOIN Users AS u ON s.UserID = u.UserID"
					+ " WHERE u.UserID = ?";

			List<ShopView> list = jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(ShopView.class), userId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Error finding store ID=" + userId + ": " + e.getMessage());
			return null;
		}
	}

	// Lấy tên cửa hàng theo shopId
	public String getShopNameById(int shopId) {
		try {
			String sql = "SELECT ShopName FROM Shops WHERE ShopID = ?";
			return jdbcTemplate.queryForObject(sql, String.class, shopId);
		} catch (Exception e) {
			System.err.println("Error when retrieving store name ID=" + shopId + ": " + e.getMessage());
			return null;
		}
	}

	public Integer getShopIdByUserId(int userId) {
		try {
			String sql = "SELECT ShopId FROM Shops WHERE UserId = ?";
			return jdbcTemplate.queryForObject(sql, Integer.class, userId);
		} catch (Exception e) {
			System.err.println("Error when retrieving shopId for UserID=" + userId + ": " + e.getMessage());
			return 0;
		}
	}

	// ✅ FIX: Update status đúng cú pháp SQL
	public boolean updateStatusShop(int shopId, int status) {
		try {
			String sql = "UPDATE Shops SET Status = ?, UpdatedAt = ? WHERE ShopID = ?";
			int rs = jdbcTemplate.update(sql, status, Timestamp.valueOf(LocalDateTime.now()), shopId);
			return rs > 0;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	// Lấy coupon đang hoạt động của 1 shop cho trang client
	public List<CouponClientView> findActiveCouponsByShop(int shopId) {
		try {
			String sql = """
					SELECT
					    c.CouponID       AS couponId,
					    c.ShopID         AS shopId,
					    c.Code           AS code,
					    ''               AS description,
					    c.DiscountType   AS discountType,
					    c.DiscountValue  AS discountValue,
					    c.MinOrderAmount AS minOrderAmount,
					    c.StartDate      AS startDate,
					    c.EndDate        AS endDate,
					    c.Status         AS status
					FROM Coupons c
					WHERE c.ShopID = ?
					  AND c.Status = 1
					  AND (c.StartDate IS NULL OR c.StartDate <= SYSDATETIME())
					  AND (c.EndDate   IS NULL OR c.EndDate   >= SYSDATETIME())
					ORDER BY c.EndDate ASC
					""";

			return jdbcTemplate.query(sql, (rs, rowNum) -> {
				CouponClientView v = new CouponClientView();
				v.setCouponId(rs.getInt("couponId"));
				v.setShopId(rs.getInt("shopId"));
				v.setCode(rs.getString("code"));
				v.setDescription(rs.getString("description"));
				v.setDiscountType(rs.getString("discountType"));
				v.setDiscountValue(rs.getBigDecimal("discountValue"));
				v.setMinOrderAmount(rs.getBigDecimal("minOrderAmount"));

				Timestamp s = rs.getTimestamp("startDate");
				if (s != null)
					v.setStartDate(s.toLocalDateTime());

				Timestamp e = rs.getTimestamp("endDate");
				if (e != null)
					v.setEndDate(e.toLocalDateTime());

				v.setStatus(rs.getInt("status"));
				return v;
			}, shopId);

		} catch (Exception e) {
			System.err.println("Error findActiveCouponsByShop shopId=" + shopId + ": " + e.getMessage());
			return List.of();
		}
	}

	// dùng cho modal chọn shop (admin/product)
	public List<ShopView> findAllForPicker() {
		String sql = """
				    SELECT
				        s.ShopID   AS shopId,
				        s.ShopName AS shopName
				    FROM Shops s
				    ORDER BY s.ShopName ASC
				""";

		return jdbcTemplate.query(sql, (rs, i) -> {
			ShopView v = new ShopView();
			v.setShopId(rs.getInt("shopId"));
			v.setShopName(rs.getString("shopName"));
			return v;
		});
	}

	// ✅ Update LastSeenAt (shop vừa online/hoạt động)
	public boolean updateLastSeenAt(int shopId, LocalDateTime lastSeenAt) {
		try {
			String sql = "UPDATE Shops SET LastSeenAt = ? WHERE ShopID = ?";
			int rows = jdbcTemplate.update(sql, lastSeenAt == null ? null : Timestamp.valueOf(lastSeenAt), shopId);
			return rows > 0;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	// ✅ Set FollowCount = value (gán trực tiếp)
	// ✅ Increment/Decrement FollowCount (delta có thể +1 hoặc -1), không âm
	public boolean updateFollowCountDelta(int shopId, int delta) {
		try {
			String sql = """
					    UPDATE Shops
					    SET FollowCount = CASE
					                        WHEN FollowCount + ? < 0 THEN 0
					                        ELSE FollowCount + ?
					                      END,
					        UpdatedAt = ?
					    WHERE ShopID = ?
					""";

			int rows = jdbcTemplate.update(sql, delta, delta, Timestamp.valueOf(LocalDateTime.now()), shopId);

			return rows > 0;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	// ✅ 1) Lấy Shop entity theo shopId (đúng entity Shop)
	public Shop findShopEntityById(int shopId) {
		try {
			String sql = "SELECT * FROM Shops WHERE ShopID = ?";
			List<Shop> list = jdbcTemplate.query(sql, rowMapperForShop, shopId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Error findShopEntityById shopId=" + shopId + ": " + e.getMessage());
			return null;
		}
	}

	// ✅ 2) Check tồn tại (nhanh, nhẹ, dùng cho validate)
	public boolean existsByShopId(int shopId) {
		try {
			String sql = "SELECT 1 FROM Shops WHERE ShopID = ?";
			Integer one = jdbcTemplate.query(sql, rs -> rs.next() ? 1 : null, shopId);
			return one != null;
		} catch (Exception e) {
			return false;
		}
	}

	// ✅ 3) Lấy owner userId theo shopId (để validate không follow shop của mình)
	public Integer getOwnerUserIdByShopId(int shopId) {
		try {
			String sql = "SELECT UserID FROM Shops WHERE ShopID = ?";
			return jdbcTemplate.queryForObject(sql, Integer.class, shopId);
		} catch (Exception e) {
			return null;
		}
	}

	// ✅ 4) (Tuỳ chọn) check shop active (Status = 1)
	public boolean isActiveShop(int shopId) {
		try {
			String sql = "SELECT Status FROM Shops WHERE ShopID = ?";
			Integer status = jdbcTemplate.queryForObject(sql, Integer.class, shopId);
			return status != null && status == 1;
		} catch (Exception e) {
			return false;
		}
	}
	public Integer getShopBystatus(Integer status) {
		try {
			String sql = "SELECT count(ShopID) FROM Shops WHERE status = ?";
			Integer rs = jdbcTemplate.queryForObject(sql, Integer.class, status);
			return rs != null ? rs : 0;
		} catch (Exception e) {
			return 0;
		}
	}

	// ✅ Find Shop entity by shopId (dùng cho follow/unfollow validate)
	public Shop findShopById(int shopId) {
		try {
			String sql = "SELECT * FROM Shops WHERE ShopID = ?";
			List<Shop> list = jdbcTemplate.query(sql, rowMapperForShop, shopId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Error findShopById shopId=" + shopId + ": " + e.getMessage());
			return null;
		}
	}
// Đếm tổng số shop
    public Long countAllShops() {
    	try {
    		String sql = "SELECT COUNT(*) FROM Shops";
            return jdbcTemplate.queryForObject(sql, Long.class);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return null;
		}
        
    }
    
    // Đếm shop đang hoạt động
    public Long countActiveShops() {
    	try {
    		  String sql = "SELECT COUNT(*) FROM Shops WHERE Status = 1";
    	        return jdbcTemplate.queryForObject(sql, Long.class);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return null;
		}
      
    }
    
    // Top shop theo doanh thu
    public List<Object[]> findTopShopsByRevenue(int limit) {
    	try {
    		 String sql = "SELECT TOP(?) s.ShopID, s.ShopName, SUM(o.TotalAmount) as Revenue " +
                     "FROM Shops s " +
                     "INNER JOIN Orders o ON s.ShopID = o.ShopID " +
                     "WHERE o.Status = 4 " +
                     "GROUP BY s.ShopID, s.ShopName " +
                     "ORDER BY Revenue DESC";
        
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Object[]{
            rs.getInt("ShopID"),
            rs.getString("ShopName"),
            rs.getDouble("Revenue")
        }, limit);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return null;
		}
       
    }

}
