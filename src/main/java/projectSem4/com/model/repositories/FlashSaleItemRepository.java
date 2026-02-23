package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.FlashSaleItem;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.stream.Collectors;

@Repository
public class FlashSaleItemRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	// ===================== RowMapper =====================

	private final RowMapper<FlashSaleItem> rowMapper = (rs, rowNum) -> {
		FlashSaleItem it = new FlashSaleItem();
		it.setFlashSaleItemId(rs.getInt("FlashSaleItemID"));
		it.setFlashSaleId(rs.getInt("FlashSaleID"));
		it.setProductId(rs.getInt("ProductID"));
		it.setQuantity(rs.getInt("Quantity"));
		it.setPercern(rs.getInt("Percern"));

		// TotalAmount có thể null
		Float total = rs.getObject("TotalAmount") != null ? rs.getFloat("TotalAmount") : null;
		it.setTotalAmount(total);

		// Status có thể null
		Integer st = (Integer) rs.getObject("Status");
		it.setStatus(st);

		return it;
	};

	// Lấy ProductID đang active flash sale (paged)
	public List<Integer> findActiveProductIdsPaged(int page, int size, String sortBy) {
		int offset = (Math.max(1, page) - 1) * Math.max(1, size);

		String orderBy = switch (String.valueOf(sortBy).toLowerCase()) {
		case "newest" -> "fs.StartDate DESC";
		case "ending" -> "fs.EndDate ASC";
		default -> "fs.StartDate DESC"; // popularity chưa có thì tạm
		};

		String sql = """
				    SELECT x.ProductID
				    FROM (
				        SELECT fsi.ProductID,
				               MAX(fs.StartDate) AS SortStart,
				               MIN(fs.EndDate)   AS SortEnd
				        FROM FlashSaleItems fsi
				        JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				        WHERE (fsi.Status IS NULL OR fsi.Status = 1)
				          AND fs.StartDate <= GETDATE()
				          AND fs.EndDate   >= GETDATE()
				        GROUP BY fsi.ProductID
				    ) x
				    ORDER BY %s
				    OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""".formatted("ending".equalsIgnoreCase(sortBy) ? "x.SortEnd ASC" : "x.SortStart DESC");

		return jdbcTemplate.query(sql, (rs, rn) -> rs.getInt(1), offset, size);
	}

	public int countActiveProductIds() {
		String sql = """
				    SELECT COUNT(DISTINCT fsi.ProductID)
				    FROM FlashSaleItems fsi
				    JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				    WHERE (fsi.Status IS NULL OR fsi.Status = 1)
				      AND fs.StartDate <= GETDATE()
				      AND fs.EndDate   >= GETDATE()
				""";
		Integer v = jdbcTemplate.queryForObject(sql, Integer.class);
		return v == null ? 0 : v;
	}

	// ===================== READ =====================

	public FlashSaleItem findById(Integer flashSaleItemId) {
		String sql = """
				    SELECT FlashSaleItemID, FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status
				    FROM FlashSaleItems
				    WHERE FlashSaleItemID = ?
				""";
		List<FlashSaleItem> list = jdbcTemplate.query(sql, rowMapper, flashSaleItemId);
		return list.isEmpty() ? null : list.get(0);
	}

	public List<FlashSaleItem> findByFlashSaleId(int flashSaleId) {
		String sql = """
				    SELECT FlashSaleItemID, FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status
				    FROM FlashSaleItems
				    WHERE FlashSaleID = ?
				    ORDER BY FlashSaleItemID DESC
				""";
		return jdbcTemplate.query(sql, rowMapper, flashSaleId);
	}

	public List<FlashSaleItem> findPagedByFlashSaleId(int flashSaleId, int page, int size) {
		int offset = (Math.max(1, page) - 1) * Math.max(1, size);

		// SQL Server paging
		String sql = """
				    SELECT FlashSaleItemID, FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status
				    FROM FlashSaleItems
				    WHERE FlashSaleID = ?
				    ORDER BY FlashSaleItemID DESC
				    OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""";
		return jdbcTemplate.query(sql, rowMapper, flashSaleId, offset, size);
	}

	public int countByFlashSaleId(int flashSaleId) {
		String sql = "SELECT COUNT(1) FROM FlashSaleItems WHERE FlashSaleID = ?";
		Integer v = jdbcTemplate.queryForObject(sql, Integer.class, flashSaleId);
		return v == null ? 0 : v;
	}

	// ===================== CREATE =====================

	public Integer createReturningId(FlashSaleItem it) {
		String sql = """
				    INSERT INTO FlashSaleItems (FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status)
				    VALUES (?, ?, ?, ?, ?, ?)
				""";
		KeyHolder keyHolder = new GeneratedKeyHolder();

		jdbcTemplate.update(conn -> {
			PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
			ps.setInt(1, it.getFlashSaleId());
			ps.setInt(2, it.getProductId());
			ps.setInt(3, it.getQuantity() == null ? 0 : it.getQuantity());
			ps.setInt(4, it.getPercern() == null ? 0 : it.getPercern());

			if (it.getTotalAmount() == null)
				ps.setNull(5, Types.FLOAT);
			else
				ps.setFloat(5, it.getTotalAmount());

			if (it.getStatus() == null)
				ps.setNull(6, Types.INTEGER);
			else
				ps.setInt(6, it.getStatus());

			return ps;
		}, keyHolder);

		Number key = keyHolder.getKey();
		return key == null ? null : key.intValue();
	}

	public int[][] bulkCreate(List<FlashSaleItem> items) {
		String sql = """
				    INSERT INTO FlashSaleItems (FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status)
				    VALUES (?, ?, ?, ?, ?, ?)
				""";

		int batchSize = 200; // tuỳ bạn
		List<int[]> results = new ArrayList<>();

		for (int start = 0; start < items.size(); start += batchSize) {
			int end = Math.min(items.size(), start + batchSize);
			List<FlashSaleItem> sub = items.subList(start, end);

			int[] r = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
				@Override
				public void setValues(PreparedStatement ps, int i) throws SQLException {
					FlashSaleItem it = sub.get(i);
					ps.setInt(1, it.getFlashSaleId());
					ps.setInt(2, it.getProductId());
					ps.setInt(3, it.getQuantity() == null ? 0 : it.getQuantity());
					ps.setInt(4, it.getPercern() == null ? 0 : it.getPercern());

					if (it.getTotalAmount() == null)
						ps.setNull(5, Types.FLOAT);
					else
						ps.setFloat(5, it.getTotalAmount());

					if (it.getStatus() == null)
						ps.setNull(6, Types.INTEGER);
					else
						ps.setInt(6, it.getStatus());
				}

				@Override
				public int getBatchSize() {
					return sub.size();
				}
			});
			results.add(r);
		}

		// convert List<int[]> => int[][]
		int[][] out = new int[results.size()][];
		for (int i = 0; i < results.size(); i++)
			out[i] = results.get(i);
		return out;
	}

	// ===================== UPDATE =====================

	public String update(FlashSaleItem it) {
		String sql = """
				    UPDATE FlashSaleItems
				    SET ProductID = ?,
				        Quantity = ?,
				        Percern = ?,
				        TotalAmount = ?,
				        Status = ?
				    WHERE FlashSaleItemID = ?
				""";

		int rows = jdbcTemplate.update(sql, it.getProductId(), it.getQuantity() == null ? 0 : it.getQuantity(),
				it.getPercern() == null ? 0 : it.getPercern(), it.getTotalAmount(), it.getStatus(),
				it.getFlashSaleItemId());

		return rows > 0 ? "Cập nhật thành công" : "Cập nhật thất bại";
	}

	// ===================== DELETE (hard delete, nếu bạn vẫn dùng)
	// =====================

	public String delete(Integer flashSaleItemId) {
		String sql = "DELETE FROM FlashSaleItems WHERE FlashSaleItemID = ?";
		int rows = jdbcTemplate.update(sql, flashSaleItemId);
		return rows > 0 ? "Xóa thành công" : "Xóa thất bại";
	}

	// ===================== EXISTS / DUP CHECK (ACTIVE ONLY) =====================

	/**
	 * Check trùng sản phẩm trong 1 flash sale, CHỈ tính item còn active (Status
	 * null/1). excludeId: bỏ qua chính nó khi update.
	 */
	public boolean existsActiveProductInFlashSale(Integer flashSaleId, Integer productId, Integer excludeId) {
		String sql = """
				    SELECT COUNT(1)
				    FROM FlashSaleItems
				    WHERE FlashSaleID = ?
				      AND ProductID = ?
				      AND (Status IS NULL OR Status = 1)
				      AND (? IS NULL OR FlashSaleItemID <> ?)
				""";
		Integer cnt = jdbcTemplate.queryForObject(sql, Integer.class, flashSaleId, productId, excludeId, excludeId);
		return cnt != null && cnt > 0;
	}

	public List<FlashSaleItem> findActiveByFlashSaleIdAndProductIds(int flashSaleId, List<Integer> productIds) {
		if (productIds == null || productIds.isEmpty())
			return Collections.emptyList();

		String inClause = productIds.stream().map(x -> "?").collect(Collectors.joining(","));
		String sql = """
				SELECT FlashSaleItemID, FlashSaleID, ProductID, Quantity, Percern, TotalAmount, Status
				FROM FlashSaleItems
				WHERE FlashSaleID = ?
				  AND ProductID IN (""" + inClause + """
				  )
				  AND (Status IS NULL OR Status = 1)
				""";

		List<Object> args = new ArrayList<>();
		args.add(flashSaleId);
		args.addAll(productIds);

		return jdbcTemplate.query(sql, rowMapper, args.toArray());
	}

	// ===================== CANCEL (UPDATE Status=2) =====================

	/** Hủy tất cả item của product (status null/1 -> 2) */
	public int markCanceledByProductId(Integer productId) {
		String sql = """
				    UPDATE FlashSaleItems
				    SET Status = 2
				    WHERE ProductID = ?
				      AND (Status IS NULL OR Status = 1)
				""";
		return jdbcTemplate.update(sql, productId);
	}

	/**
	 * Hủy item của product nhưng CHỈ trong FlashSale đang hiệu lực theo thời gian
	 */
	public int markCanceledActiveByProductId(Integer productId) {
		String sql = """
				    UPDATE fsi
				    SET fsi.Status = 2
				    FROM FlashSaleItems fsi
				    JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				    WHERE fsi.ProductID = ?
				      AND (fsi.Status IS NULL OR fsi.Status = 1)
				      AND GETDATE() >= fs.StartDate
				      AND GETDATE() <= fs.EndDate
				""";
		return jdbcTemplate.update(sql, productId);
	}

	/** Hủy item theo flashSaleId + productId (status null/1 -> 2) */
	public int markCanceledByFlashSaleIdAndProductId(Integer flashSaleId, Integer productId) {
		String sql = """
				    UPDATE FlashSaleItems
				    SET Status = 2
				    WHERE FlashSaleID = ?
				      AND ProductID = ?
				      AND (Status IS NULL OR Status = 1)
				""";
		return jdbcTemplate.update(sql, flashSaleId, productId);
	}

	// ===================== REVENUE =====================

	public int addToTotalAmount(Integer flashSaleItemId, double amount) {
		String sql = """
				    UPDATE FlashSaleItems
				    SET TotalAmount = ISNULL(TotalAmount, 0) + ?
				    WHERE FlashSaleItemID = ?
				""";
		return jdbcTemplate.update(sql, amount, flashSaleItemId);
	}

	// ===================== DTO QUERIES (FlashSaleForProductDTO)
	// =====================

	/**
	 * Lấy flash sale đang hiệu lực (theo thời gian) cho productId. ✅ lọc thêm item
	 * active: (Status null/1)
	 */
	public FlashSaleForProductDTO findActiveFlashSaleByProductId(Integer productId) {
		String sql = """
				    SELECT TOP 1
				        fs.FlashSaleID     AS flashSaleId,
				        fs.Name            AS flashSaleName,
				        fs.StartDate       AS startDate,
				        fs.EndDate         AS endDate,
				        fsi.FlashSaleItemID AS flashSaleItemId,
				        fsi.ProductID      AS productId,
				        fsi.Quantity       AS quantity,
				        fsi.Percern        AS percern,
				        fsi.Status         AS status
				    FROM FlashSaleItems fsi
				    JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				    WHERE fsi.ProductID = ?
				      AND (fsi.Status IS NULL OR fsi.Status = 1)
				      AND GETDATE() >= fs.StartDate
				      AND GETDATE() <= fs.EndDate
				    ORDER BY fs.StartDate DESC
				""";

		List<FlashSaleForProductDTO> list = jdbcTemplate.query(sql, (rs, rn) -> {
			FlashSaleForProductDTO d = new FlashSaleForProductDTO();
			d.setFlashSaleId(rs.getInt("flashSaleId"));
			d.setFlashSaleName(rs.getString("flashSaleName"));
			d.setFlashSaleItemId(rs.getInt("flashSaleItemId"));
			d.setProductId(rs.getInt("productId"));
			d.setQuantity(rs.getInt("quantity"));
			d.setPercern((Integer) rs.getObject("percern"));
			d.setStatus((Integer) rs.getObject("status"));

			Timestamp st = rs.getTimestamp("startDate");
			Timestamp en = rs.getTimestamp("endDate");
			if (st != null)
				d.setStartDate(st.toLocalDateTime());
			if (en != null)
				d.setEndDate(en.toLocalDateTime());
			return d;
		}, productId);

		return list.isEmpty() ? null : list.get(0);
	}

	/**
	 * Lấy tất cả flash sale (lịch sử) theo productId. Nếu bạn muốn chỉ lấy active
	 * thì thêm filter status null/1.
	 */
	public List<FlashSaleForProductDTO> findAllFlashSalesByProductId(Integer productId) {
		String sql = """
				    SELECT
				        fs.FlashSaleID     AS flashSaleId,
				        fs.Name            AS flashSaleName,
				        fs.StartDate       AS startDate,
				        fs.EndDate         AS endDate,
				        fsi.FlashSaleItemID AS flashSaleItemId,
				        fsi.ProductID      AS productId,
				        fsi.Quantity       AS quantity,
				        fsi.Percern        AS percern,
				        fsi.Status         AS status
				    FROM FlashSaleItems fsi
				    JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				    WHERE fsi.ProductID = ?
				    ORDER BY fs.StartDate DESC
				""";

		return jdbcTemplate.query(sql, (rs, rn) -> {
			FlashSaleForProductDTO d = new FlashSaleForProductDTO();
			d.setFlashSaleId(rs.getInt("flashSaleId"));
			d.setFlashSaleName(rs.getString("flashSaleName"));
			d.setFlashSaleItemId(rs.getInt("flashSaleItemId"));
			d.setProductId(rs.getInt("productId"));
			d.setQuantity(rs.getInt("quantity"));
			d.setPercern((Integer) rs.getObject("percern"));
			d.setStatus((Integer) rs.getObject("status"));

			Timestamp st = rs.getTimestamp("startDate");
			Timestamp en = rs.getTimestamp("endDate");
			if (st != null)
				d.setStartDate(st.toLocalDateTime());
			if (en != null)
				d.setEndDate(en.toLocalDateTime());
			return d;
		}, productId);
	}

 // Cộng dồn số tiền đã bán
    public int addToTotalAmount(int flashSaleItemId, Float delta) {
    	try {
    		 final String sql = """
    		            UPDATE FlashSaleItems
    		               SET TotalAmount = TotalAmount + ?
    		             WHERE FlashSaleItemID = ?
    		        """;
    		        return jdbcTemplate.update(sql, delta, flashSaleItemId);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return 0;
		}
       
    }
    // tru số tiền da hoan
    public Boolean updateTotalAmount(String type, int idFlashSale, BigDecimal delta, int productId) {
    	try {
    		String sql;
    		var rs = 0;
    		if("plus".equals(type)) {
    			sql = "update FlashSaleItems SET TotalAmount = TotalAmount + ? where FlashSaleID = ? and ProductID = ? ";
    			rs = jdbcTemplate.update(sql, delta, idFlashSale, productId);
    		} else {
    			sql = """
        				UPDATE FlashSaleItems
        				SET TotalAmount = CASE
        				    WHEN TotalAmount - ? < 0 THEN 0
        				    ELSE TotalAmount - ?
        				END
        				WHERE FlashSaleID = ? AND ProductID = ?
        				""";
    			rs = jdbcTemplate.update(sql, delta, delta, idFlashSale, productId);
    		}
			if(rs > 0) {
				return true;
			}
		} catch (Exception e) {
			e.printStackTrace();
			
		}
    	return false;
    	
    }

    // Tìm theo danh sách product
    public List<FlashSaleItem> findByFlashSaleIdAndProductIds(int flashSaleId, List<Integer> productIds) {
        if (productIds == null || productIds.isEmpty()) return List.of();
        String placeholders = String.join(",", productIds.stream().map(x -> "?").toList());
        String sql = "SELECT * FROM FlashSaleItems WHERE FlashSaleID = ? AND ProductID IN (" + placeholders + ")";
        List<Object> args = new ArrayList<>();
        args.add(flashSaleId);
        args.addAll(productIds);
        try {
            return jdbcTemplate.query(sql, rowMapper, args.toArray());
        } catch (Exception e) {
            System.err.println("Lỗi findByFlashSaleIdAndProductIds: " + e.getMessage());
            return List.of();
        }
    }

    /* ========== JOIN với FlashSales để lấy theo productId ========== */

    // Mapper cho DTO khi JOIN với FlashSales
    private final RowMapper<FlashSaleForProductDTO> rowMapperFs = (rs, rowNum) -> {
        FlashSaleForProductDTO d = new FlashSaleForProductDTO();
        d.setFlashSaleItemId(rs.getInt("FlashSaleItemID"));
        d.setFlashSaleId(rs.getInt("FlashSaleID"));


        d.setProductId(rs.getInt("ProductID"));
        d.setQuantity(rs.getInt("Quantity"));
        d.setPercern(rs.getInt("Percern"));
        d.setTotalAmount(rs.getFloat("TotalAmount"));
        Timestamp s = rs.getTimestamp("StartDate");
        Timestamp e = rs.getTimestamp("EndDate");
        d.setStartDate(s == null ? null : s.toLocalDateTime());
        d.setEndDate(e == null ? null : e.toLocalDateTime());



        return d;
    };

    /** Lấy TẤT CẢ flash sale (mọi thời điểm) chứa productId. */
    public List<FlashSaleForProductDTO> findAllFlashSalesByProductId(int productId) {
        final String sql = """
            SELECT i.FlashSaleItemID, i.FlashSaleID, i.ProductID, i.Quantity, i.Percern, i.TotalAmount,
                   f.StartDate, f.EndDate
              FROM FlashSaleItems i
              JOIN FlashSales f ON f.FlashSaleID = i.FlashSaleID
             WHERE i.ProductID = ?
             ORDER BY f.StartDate DESC
        """;
        return jdbcTemplate.query(sql, rowMapperFs, productId);
    }

    /** Lấy flash sale ĐANG HIỆU LỰC cho productId (ưu tiên kết thúc sớm nhất). */
    public FlashSaleForProductDTO findActiveFlashSaleByProductId(int productId) {
        final String sql = """
            SELECT TOP 1
                   i.FlashSaleItemID, i.FlashSaleID, i.ProductID, i.Quantity, i.Percern, i.TotalAmount,
                   f.StartDate, f.EndDate
              FROM FlashSaleItems i
              JOIN FlashSales f ON f.FlashSaleID = i.FlashSaleID
             WHERE i.ProductID = ?
               AND f.StartDate <= CURRENT_TIMESTAMP
               AND f.EndDate   >= CURRENT_TIMESTAMP
             ORDER BY f.EndDate ASC
        """;
        List<FlashSaleForProductDTO> list = jdbcTemplate.query(sql, rowMapperFs, productId);
        return list.isEmpty() ? null : list.get(0);
    }
    
//    public int updateQuantityAll(int flashSaleItemId, float delta) {
//    	try {
//	        String sql = "UPDATE coupons SET UsedCount = ? WHERE CouponID = ?";
//
//	        int[][] results = jdbc.batchUpdate(sql, coupons, coupons.size(), (ps, coupon) -> {
//	        	var usedCount =  coupon.getUsedCount();
//	        	if("plus".equals(type)) {
//	        		usedCount += 1;
//	        	} else {
//	        		usedCount -= 1;
//	        	}
//	            ps.setInt(1, usedCount);
//	            ps.setInt(2, coupon.getCouponId());
//	        });
//
//	        // Tính tổng số dòng được cập nhật (mỗi batch có thể chứa nhiều phần tử)
//	        int updatedCount = Arrays.stream(results)
//	                                 .flatMapToInt(Arrays::stream)
//	                                 .sum();
//
//	        return updatedCount == coupons.size();
//
//	    } catch (Exception e) {
//	        System.out.println("Error updating tokens: " + e.getMessage());
//	        return false;
//	    }
//    }
    public Boolean updateQuantity(String type, int idFlashSale, int productId, int quantity) {
    	try {
    		String sql;
    		if("plus".equals(type)) {
    			sql = "update FlashSaleItems set Quantity = Quantity + ? where FlashSaleID = ? and ProductID = ? ";
    		} else {
    			sql = "update FlashSaleItems set Quantity = Quantity - ? where FlashSaleID = ? and ProductID = ? ";
    		}
    		
    		
    		var rs = jdbcTemplate.update(sql, quantity, idFlashSale, productId);
			if(rs > 0) {
				return true;
			}
		} catch (Exception e) {
			e.printStackTrace();
			
		}
    	return false;
    }
	// ===================== CLIENT LIST (by status + search + sort)
	// =====================

	/**
	 * Client: lấy danh sách ProductID theo status (ONGOING/UPCOMING/ENDED), có
	 * search q theo ProductName, có sortBy.
	 */
	public List<Integer> findProductIdsByStatusPaged(int page, int size, String status, String sortBy, String q) {
		int offset = (Math.max(1, page) - 1) * Math.max(1, size);

		String st = (status == null ? "ONGOING" : status.trim().toUpperCase(Locale.ROOT));
		String keyword = (q == null ? "" : q.trim());

		// WHERE time condition theo tab
		String timeWhere = switch (st) {
		case "UPCOMING" -> "fs.StartDate > GETDATE()";
		case "ENDED" -> "fs.EndDate < GETDATE()";
		default -> "fs.StartDate <= GETDATE() AND fs.EndDate >= GETDATE()"; // ONGOING
		};

		// ORDER BY theo sortBy
		String sb = (sortBy == null ? "ending" : sortBy.trim().toLowerCase(Locale.ROOT));
		String orderBy = switch (sb) {
		case "popular" -> "x.SortSold DESC, x.SortStart DESC";
		case "newest" -> "x.SortStart DESC";
		case "priceasc" -> "x.SortSalePrice ASC, x.SortStart DESC";
		case "pricedesc" -> "x.SortSalePrice DESC, x.SortStart DESC";
		case "discount" -> "x.SortDiscount DESC, x.SortStart DESC";
		case "ending" -> "x.SortEnd ASC";
		default -> "x.SortEnd ASC";
		};

		String sql = ("""
				;WITH x AS (
				    SELECT
				        fsi.ProductID,

				        MAX(fs.StartDate) AS SortStart,
				        MIN(fs.EndDate)   AS SortEnd,

				        MAX(ISNULL(fsi.Percern, 0)) AS SortDiscount,
				        MAX(ISNULL(fsi.TotalAmount, 0)) AS SortSold,

				        -- Min base price từ variants (nếu không có variants -> NULL)
				        MIN(pv.Price) AS MinBasePrice,

				        -- Sale price để sort (base * (100 - percern)/100)
				        MIN(
				            CASE
				                WHEN pv.Price IS NULL THEN NULL
				                WHEN ISNULL(fsi.Percern,0) <= 0 THEN pv.Price
				                ELSE (pv.Price * (100.0 - ISNULL(fsi.Percern,0)) / 100.0)
				            END
				        ) AS SortSalePrice
				    FROM FlashSaleItems fsi
				    JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				    JOIN Products p ON p.ProductID = fsi.ProductID
				    LEFT JOIN ProductVariants pv ON pv.ProductID = fsi.ProductID
				    WHERE (fsi.Status IS NULL OR fsi.Status = 1)
				      AND %s
				      AND (? = '' OR p.ProductName LIKE ('%%' + ? + '%%'))
				    GROUP BY fsi.ProductID
				)
				SELECT x.ProductID
				FROM x
				ORDER BY %s
				OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
				""").formatted(timeWhere, orderBy);

		return jdbcTemplate.query(sql, (rs, rn) -> rs.getInt(1), keyword, keyword, offset, size);
	}

	/**
	 * Client: đếm total ProductID theo status + search q (để tính totalPages)
	 */
	public int countProductIdsByStatus(String status, String q) {
		String st = (status == null ? "ONGOING" : status.trim().toUpperCase(Locale.ROOT));
		String keyword = (q == null ? "" : q.trim());

		String timeWhere = switch (st) {
		case "UPCOMING" -> "fs.StartDate > GETDATE()";
		case "ENDED" -> "fs.EndDate < GETDATE()";
		default -> "fs.StartDate <= GETDATE() AND fs.EndDate >= GETDATE()"; // ONGOING
		};

		String sql = ("""
				SELECT COUNT(DISTINCT fsi.ProductID)
				FROM FlashSaleItems fsi
				JOIN FlashSales fs ON fs.FlashSaleID = fsi.FlashSaleID
				JOIN Products p ON p.ProductID = fsi.ProductID
				WHERE (fsi.Status IS NULL OR fsi.Status = 1)
				  AND %s
				  AND (? = '' OR p.ProductName LIKE ('%%' + ? + '%%'))
				""").formatted(timeWhere);

		Integer v = jdbcTemplate.queryForObject(sql, Integer.class, keyword, keyword);
		return v == null ? 0 : v;
	}

}
