package projectSem4.com.model.repositories;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.enums.CouponEnums.CouponType;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Repository
public class CouponRepository {

	private final JdbcTemplate jdbc;

	public CouponRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	private final RowMapper<Coupon> mapper = (rs, rowNum) -> {
		Coupon c = new Coupon();
		c.setCouponID(rs.getInt("CouponID"));
		c.setCode(rs.getString("Code"));

		String ct = rs.getString("CouponType");
		if (ct != null)
			ct = ct.trim().toUpperCase();
		try {
			c.setCouponType(CouponType.valueOf(ct));
		} catch (Exception ex) {
			int shopIdTmp = rs.getInt("ShopID");
			c.setCouponType(rs.wasNull() ? CouponType.PLATFORM : CouponType.SHOP);
		}

		c.setDiscountType(rs.getString("DiscountType"));
		c.setDiscountValue(rs.getBigDecimal("DiscountValue"));
		c.setMaxDiscount(rs.getBigDecimal("MaxDiscount"));
		c.setMinOrderAmount(rs.getBigDecimal("MinOrderAmount"));
		c.setStartDate(rs.getTimestamp("StartDate").toLocalDateTime());
		c.setEndDate(rs.getTimestamp("EndDate").toLocalDateTime());
		c.setUsageLimit(rs.getInt("UsageLimit"));
		c.setUsedCount(rs.getInt("UsedCount"));

		int shopId = rs.getInt("ShopID");
		c.setShopID(rs.wasNull() ? null : shopId);

		c.setStatus(rs.getInt("Status"));
		return c;
	};

	// =========================================================
	// ✅ ADMIN LIST/COUNT THEO shopId:
	// - shopId == null => coupon sàn (ShopID IS NULL, PLATFORM/FREESHIP)
	// - shopId != null => coupon shop (ShopID = ?, SHOP)
	// =========================================================

	public List<Coupon> adminFind(int page, int size, String q, Integer status, String discountType,
			LocalDateTime startFrom, LocalDateTime startTo, Integer shopIdOrNull) {

		String kw = (q == null) ? "" : q.trim();
		String dt = (discountType == null) ? "" : discountType.trim().toUpperCase();

		StringBuilder sql = new StringBuilder("""
				        SELECT * FROM Coupons
				        WHERE 1=1
				""");

		ArrayList<Object> params = new ArrayList<>();

		if (shopIdOrNull == null) {
			// ✅ SÀN
			sql.append(" AND ShopID IS NULL AND CouponType IN ('PLATFORM','FREESHIP') ");
		} else {
			// ✅ SHOP
			sql.append(" AND ShopID = ? AND CouponType = 'SHOP' ");
			params.add(shopIdOrNull);
		}

		sql.append(" AND (? = '' OR Code LIKE '%' + ? + '%') ");
		params.add(kw);
		params.add(kw);

		if (status != null) {
			sql.append(" AND Status = ? ");
			params.add(status);
		}

		if (!dt.isEmpty()) {
			sql.append(" AND UPPER(DiscountType) = ? ");
			params.add(dt);
		}

		if (startFrom != null && startTo != null) {
			sql.append(" AND StartDate >= ? AND StartDate < ? ");
			params.add(Timestamp.valueOf(startFrom));
			params.add(Timestamp.valueOf(startTo));
		}

		sql.append("""
				        ORDER BY CouponID DESC
				        OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""");
		params.add(page * size);
		params.add(size);

		return jdbc.query(sql.toString(), mapper, params.toArray());
	}

	public int adminCount(String q, Integer status, String discountType, LocalDateTime startFrom, LocalDateTime startTo,
			Integer shopIdOrNull) {

		String kw = (q == null) ? "" : q.trim();
		String dt = (discountType == null) ? "" : discountType.trim().toUpperCase();

		StringBuilder sql = new StringBuilder("""
				        SELECT COUNT(*) FROM Coupons
				        WHERE 1=1
				""");

		ArrayList<Object> params = new ArrayList<>();

		if (shopIdOrNull == null) {
			sql.append(" AND ShopID IS NULL AND CouponType IN ('PLATFORM','FREESHIP') ");
		} else {
			sql.append(" AND ShopID = ? AND CouponType = 'SHOP' ");
			params.add(shopIdOrNull);
		}

		sql.append(" AND (? = '' OR Code LIKE '%' + ? + '%') ");
		params.add(kw);
		params.add(kw);

		if (status != null) {
			sql.append(" AND Status = ? ");
			params.add(status);
		}

		if (!dt.isEmpty()) {
			sql.append(" AND UPPER(DiscountType) = ? ");
			params.add(dt);
		}

		if (startFrom != null && startTo != null) {
			sql.append(" AND StartDate >= ? AND StartDate < ? ");
			params.add(Timestamp.valueOf(startFrom));
			params.add(Timestamp.valueOf(startTo));
		}

		Integer total = jdbc.queryForObject(sql.toString(), Integer.class, params.toArray());
		return total == null ? 0 : total;
	}

	// =========================================================
	// PLATFORM (giữ để dùng ở public API / tương thích)
	// =========================================================

	public List<Coupon> findAllPlatform(int page, int size, String q) {
		return findAllPlatform(page, size, q, null, null, null, null);
	}

	public List<Coupon> findAllPlatform(int page, int size, String q, Integer status, String discountType,
			LocalDateTime startFrom, LocalDateTime startTo) {

		String kw = (q == null) ? "" : q.trim();
		String dt = (discountType == null) ? "" : discountType.trim().toUpperCase();

		StringBuilder sql = new StringBuilder("""
				        SELECT * FROM Coupons
				        WHERE ShopID IS NULL
				          AND CouponType IN ('PLATFORM','FREESHIP')
				          AND (? = '' OR Code LIKE '%' + ? + '%')
				""");

		ArrayList<Object> params = new ArrayList<>();
		params.add(kw);
		params.add(kw);

		if (status != null) {
			sql.append(" AND Status = ? ");
			params.add(status);
		}

		if (!dt.isEmpty()) {
			sql.append(" AND UPPER(DiscountType) = ? ");
			params.add(dt);
		}

		if (startFrom != null && startTo != null) {
			sql.append(" AND StartDate >= ? AND StartDate < ? ");
			params.add(Timestamp.valueOf(startFrom));
			params.add(Timestamp.valueOf(startTo));
		}

		sql.append("""
				        ORDER BY CouponID DESC
				        OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""");
		params.add(page * size);
		params.add(size);

		return jdbc.query(sql.toString(), mapper, params.toArray());
	}

	// =========================================================
	// SHOP list/count (giữ)
	// =========================================================

	public List<Coupon> findAllByShop(int shopId, int page, int size, String q) {
		String sql = """
				        SELECT * FROM Coupons
				        WHERE ShopID = ?
				          AND CouponType = 'SHOP'
				          AND (? = '' OR Code LIKE '%' + ? + '%')
				        ORDER BY CouponID DESC
				        OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""";
		String kw = q == null ? "" : q.trim();
		return jdbc.query(sql, mapper, shopId, kw, kw, page * size, size);
	}

	public int countByShop(int shopId, String q) {
		String sql = """
				        SELECT COUNT(*) FROM Coupons
				        WHERE ShopID = ?
				          AND CouponType = 'SHOP'
				          AND (? = '' OR Code LIKE '%' + ? + '%')
				""";
		String kw = q == null ? "" : q.trim();
		Integer total = jdbc.queryForObject(sql, Integer.class, shopId, kw, kw);
		return total == null ? 0 : total;
	}

	// =========================================================
	// COMMON CRUD
	// =========================================================

	public Optional<Coupon> findById(int id) {
		String sql = "SELECT * FROM Coupons WHERE CouponID = ?";
		var list = jdbc.query(sql, mapper, id);
		return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
	}

	public boolean existsCodePlatform(String code) {
		String sql = """
				        SELECT 1 FROM Coupons
				        WHERE Code = ?
				          AND ShopID IS NULL
				          AND CouponType IN ('PLATFORM','FREESHIP')
				""";
		return !jdbc.query(sql, (rs, rn) -> 1, code).isEmpty();
	}

	public boolean existsCodeInShop(String code, int shopId) {
		String sql = "SELECT 1 FROM Coupons WHERE Code = ? AND ShopID = ? AND CouponType='SHOP'";
		return !jdbc.query(sql, (rs, rn) -> 1, code, shopId).isEmpty();
	}

	public void insertPlatform(Coupon c) {
		try {
			String sql = """
					        INSERT INTO Coupons
					          (Code, CouponType, DiscountType, DiscountValue, MaxDiscount, MinOrderAmount,
					           StartDate, EndDate, UsageLimit, UsedCount, ShopID, Status)
					        VALUES (?,?,?,?,?,?,?,?,?,?,NULL,?)
					""";

			jdbc.update(sql, c.getCode(), c.getCouponType().name(), c.getDiscountType(), c.getDiscountValue(),
					c.getMaxDiscount(), c.getMinOrderAmount(), Timestamp.valueOf(c.getStartDate()),
					Timestamp.valueOf(c.getEndDate()), c.getUsageLimit(), c.getUsedCount(), c.getStatus());
		} catch (Exception e) {
			e.printStackTrace();

		}
	}

	public int insertForShop(Coupon c) {
		try {
			String sql = """
					        INSERT INTO Coupons
					          (Code, CouponType, DiscountType, DiscountValue, MaxDiscount, MinOrderAmount,
					           StartDate, EndDate, UsageLimit, UsedCount, ShopID, Status)
					        VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
					""";
			return jdbc.update(sql, c.getCode(), CouponType.SHOP.name(), c.getDiscountType(), c.getDiscountValue(),
					c.getMaxDiscount(), c.getMinOrderAmount(), Timestamp.valueOf(c.getStartDate()),
					Timestamp.valueOf(c.getEndDate()), c.getUsageLimit(), c.getUsedCount(), c.getShopID(),
					c.getStatus());

		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}

	}

	public boolean updatePlatform(Coupon c) {
		try {
			String sql = """
					        UPDATE Coupons
					        SET Code = ?, CouponType = ?, DiscountType = ?, DiscountValue = ?,
					            MaxDiscount = ?, MinOrderAmount = ?, StartDate = ?, EndDate = ?,
					            UsageLimit = ?, UsedCount = ?, Status = ?
					        WHERE CouponID = ?
					          AND ShopID IS NULL
					          AND CouponType IN ('PLATFORM','FREESHIP')
					""";

			var rs =  jdbc.update(sql, c.getCode(), c.getCouponType().name(), c.getDiscountType(), c.getDiscountValue(),
					c.getMaxDiscount(), c.getMinOrderAmount(), Timestamp.valueOf(c.getStartDate()),
					Timestamp.valueOf(c.getEndDate()), c.getUsageLimit(), c.getUsedCount(), c.getStatus(),
					c.getCouponId());
			return rs > 0;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}

	public int updateForShop(Coupon c) {
		try {
			String sql = """
					        UPDATE Coupons
					        SET Code=?, CouponType=?, DiscountType=?, DiscountValue=?, MaxDiscount=?, MinOrderAmount=?,
					            StartDate=?, EndDate=?, UsageLimit=?, UsedCount=?, Status=?
					        WHERE CouponID=? AND ShopID=? AND CouponType='SHOP'
					""";
			return jdbc.update(sql, c.getCode(), CouponType.SHOP.name(), c.getDiscountType(), c.getDiscountValue(),
					c.getMaxDiscount(), c.getMinOrderAmount(), Timestamp.valueOf(c.getStartDate()),
					Timestamp.valueOf(c.getEndDate()), c.getUsageLimit(), c.getUsedCount(), c.getStatus(),
					c.getCouponId(), c.getShopID());
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int deletePlatform(int id) {
		try {
			return jdbc.update("""
					        DELETE FROM Coupons
					        WHERE CouponID=?
					          AND ShopID IS NULL
					          AND CouponType IN ('PLATFORM','FREESHIP')
					""", id);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;
		}
	}

	public int deleteForShop(int id, int shopId) {
		try {
			return jdbc.update("DELETE FROM Coupons WHERE CouponID=? AND ShopID=? AND CouponType='SHOP'", id, shopId);
		} catch (Exception e) {
			e.printStackTrace();
			return 0;

			// TODO: handle exception
		}
	}

//	Tìm Coupon theo code
	public Coupon findByCode(String CouponCode) {
		try {
			String sql = "SELECT * FROM Coupons WHERE Code = ?" + "              AND Status = 1"
					+ "              AND GETDATE() BETWEEN StartDate AND EndDate"
					+ "              AND UsedCount < UsageLimit";
			List<Coupon> Coupon = jdbc.query(sql, mapper, CouponCode);
			return Coupon.isEmpty() ? null : Coupon.get(0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public Coupon findById(long id) {
		try {
			String sql = "SELECT * FROM Coupons WHERE CouponID = ?" + "              AND Status = 1"
					+ "              AND GETDATE() BETWEEN StartDate AND EndDate"
					+ "              AND UsedCount < UsageLimit";
			List<Coupon> Coupon = jdbc.query(sql, mapper, id);
			return Coupon.isEmpty() ? null : Coupon.get(0);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public List<Coupon> findByShopId(int shopId) {
		try {
			String sql = """
					        SELECT * FROM Coupons
					        WHERE ShopID = ?
					          AND CouponType = 'SHOP'
					          AND Status = 1
					          AND GETDATE() BETWEEN StartDate AND EndDate
					          AND UsedCount < UsageLimit
					        ORDER BY CouponID DESC
					""";
			return jdbc.query(sql, mapper, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả voucher bằng shopID: " + e.getMessage());
			return List.of();
		}
	}

	// Lấy Coupon theo couponType
	public List<Coupon> findByType(String couponType) {
		try {
			String sql = "SELECT * FROM Coupons WHERE CouponType = ?" + "              AND Status = 1"
					+ "              AND GETDATE() BETWEEN StartDate AND EndDate"
					+ "              AND UsedCount < UsageLimit";
			;
			return jdbc.query(sql, mapper, couponType);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả voucher bang couponType: " + e.getMessage());
			return List.of();
		}
	}

	public List<Coupon> findByType(String couponType, int shopId) {
		try {
			String sql = "SELECT * FROM Coupons WHERE CouponType = ? and ShopID = ? AND Status = 1"
					+ "              AND GETDATE() BETWEEN StartDate AND EndDate"
					+ "              AND UsedCount < UsageLimit";
			;
			return jdbc.query(sql, mapper, couponType, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả voucher bang couponType: " + e.getMessage());
			return List.of();
		}
	}
	public List<Coupon> getAllUserUnusedByType(String couponType, int shopId,int buyerId) {
		try {
			String sql = """
					SELECT c.*
							FROM Coupons c
							WHERE c.Status = 1
							  AND GETDATE() BETWEEN c.StartDate AND c.EndDate
							  AND c.CouponType = ? 
							  AND c.ShopID = ?
							  AND c.UsedCount < c.UsageLimit
							  AND NOT EXISTS (
							      SELECT 1
							      FROM OrderDiscounts od
							      JOIN Orders o ON o.OrderID = od.OrderID
							      WHERE od.CouponID = c.CouponID
							        AND o.BuyerID = ?
							  );
					""";
			;
			return jdbc.query(sql, mapper, couponType, shopId, buyerId);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả voucher bang couponType: " + e.getMessage());
			return List.of();
		}
	}
	
	public List<Coupon> getAllUserUnusedByType(String couponType, int buyerId) {
		try {
			String sql = """
						SELECT c.*
							FROM Coupons c
							WHERE c.Status = 1
							  AND GETDATE() BETWEEN c.StartDate AND c.EndDate
							  AND c.CouponType = ?
							  AND c.UsedCount < c.UsageLimit
							  AND NOT EXISTS (
							      SELECT 1
							      FROM OrderDiscounts od
							      JOIN Orders o ON o.OrderID = od.OrderID
							      WHERE od.CouponID = c.CouponID
							        AND o.BuyerID = ?
							  );
					
					""";
			;
			var rs = jdbc.query(sql, mapper, couponType, buyerId);
			return rs; 
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả voucher bang couponType: " + e.getMessage());
			return List.of();
		}
	}

	public List<Coupon> findAllCoupons() {
		try {
			String sql = "SELECT * FROM Coupons Where Status != 0 ORDER BY CouponId DESC ";
			return jdbc.query(sql, mapper);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả cửa hàng: " + e.getMessage());
			return List.of();
		}
	}

	// Tìm Coupon theo trang và số lượng
	public List<Coupon> findAllPaged(int page, int size) {
		try {
			int offset = (page - 1) * size;
			String sql = "SELECT * FROM Coupons ORDER BY CouponId DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
			return jdbc.query(sql, mapper, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	public Boolean uploadUsedCount(String type, int couponId) {
		try {
			var c = findById(couponId);
			if (c.isEmpty()) {
				return false;
			}
			var coupon = c.get();
			var usedCount = coupon.getUsedCount();
			String sql = "Update Coupons set UsedCount = ? where CouponID = ?";
			if ("plus".equals(type)) {
				usedCount += 1;
			} else {
				usedCount -= 1;
			}
			var rs = jdbc.update(sql, usedCount, couponId);
			if (rs >= 1) {
				return true;
			}
		} catch (Exception e) {
			e.printStackTrace();

		}
		return false;
	}

	public Boolean uploadUsedCountAll(String type, List<Coupon> coupons) {
		try {
			String sql = "UPDATE Coupons SET UsedCount = ? WHERE CouponID = ?";

			int[][] results = jdbc.batchUpdate(sql, coupons, coupons.size(), (ps, coupon) -> {
				var usedCount = coupon.getUsedCount();
				if ("plus".equals(type)) {
					usedCount += 1;
				} else {
					usedCount -= 1;
				}
				ps.setInt(1, usedCount);
				ps.setInt(2, coupon.getCouponId());
			});

			// Tính tổng số dòng được cập nhật (mỗi batch có thể chứa nhiều phần tử)
			int updatedCount = Arrays.stream(results).flatMapToInt(Arrays::stream).sum();

			return updatedCount == coupons.size();

		} catch (Exception e) {
			System.out.println("Error updating tokens: " + e.getMessage());
			return false;
		}
	}

	public List<Coupon> getCouponByOId(String orderId) {
		try {
			String sql = "SELECT * FROM Coupons c " + "JOIN OrderDiscounts od ON od.CouponID = c.CouponID WHere "
					+ " od.OrderID = ? ";

			var rows = jdbc.query(sql, mapper, orderId);

			return rows.isEmpty() ? null : rows;
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}

	}

}
