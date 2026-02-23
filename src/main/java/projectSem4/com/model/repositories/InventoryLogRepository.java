package projectSem4.com.model.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.dto.InventoryStats;
import projectSem4.com.model.entities.InventoryLog;
import projectSem4.com.model.entities.ProductVariant;

@Repository
public class InventoryLogRepository {
	  protected static final ProductVariant pr = null;



	@Autowired
	    private JdbcTemplate jdbcTemplate;
	  

	  
	  private RowMapper<ProductVariant> variantRowMapper = new RowMapper<ProductVariant>() {
	        @Override
	        public ProductVariant mapRow(ResultSet rs, int rowNum) throws SQLException {
	        	ProductVariant pr = new ProductVariant();          
	        	pr.setVariantId(rs.getLong("VariantID"));
	            pr.setProductId(rs.getInt("ProductID"));
	            pr.setVarianName(rs.getString("VariantName"));
	            pr.setSKU(rs.getString("SKU"));
	            pr.setImage(rs.getString("Image"));
	            pr.setPrice(rs.getDouble("Price"));
//	            pr.setStockQuantity(rs.getInt("StockQuantity"));
	            pr.setStockQuantity(rs.getInt("CalculatedStock"));
	            pr.setStatus(rs.getBoolean("Status"));
	            pr.setCreatedAt(rs.getTimestamp("CreatedAt") != null ? 
	                    rs.getTimestamp("CreatedAt").toLocalDateTime() : null);
	            pr.setUpdatedAt(rs.getTimestamp("UpdatedAt") != null ? 
	                    rs.getTimestamp("UpdatedAt").toLocalDateTime() : null);
	      	  
	            try {
	            	pr.setProductName(rs.getString("ProductName"));
	            } catch (SQLException e) {
	            	pr.setProductName("");
	            }
	      	  return pr;
	        }
	    };

	    // RowMapper cho InventoryLog
	    private RowMapper<InventoryLog> rowMapperForInventoryLog = new RowMapper<InventoryLog>() {
	        @Override
	        public InventoryLog mapRow(ResultSet rs, int rowNum) throws SQLException {
	            InventoryLog log = new InventoryLog();
	            log.setLogId(rs.getInt("LogID"));
	            log.setVariantId(rs.getLong("VariantID"));
	            log.setLogType(rs.getString("LogType"));
	            log.setQuantity(rs.getInt("Quantity"));
	            log.setUnitCost(rs.getBigDecimal("UnitCost"));
	            log.setRemaining(rs.getInt("Remaining"));
	            log.setRefOrderId(rs.getString("RefOrderID"));
	            log.setRefImportId(rs.getInt("RefImportID"));
//	            log.setRefOrderId(rs.getInt("RefOrderID"));
	            Timestamp ts = rs.getTimestamp("CreatedAt");
	            log.setCreatedAt(ts != null ? ts.toLocalDateTime() : null);
	         // These come from JOIN with ProductVariants and Products tables
	            try {
	                log.setVariantName(rs.getString("VariantName"));
	                log.setProductName(rs.getString("ProductName"));
	            } catch (SQLException e) {
	                log.setVariantName("");
	                log.setProductName("");
	            }
	            
	            return log;
	        }
	    };

	    // Thêm log mới
	    public int addLog(InventoryLog log) {
	        String sql = "INSERT INTO InventoryLogs (VariantID, LogType, Quantity, UnitCost, Remaining, RefOrderID, CreatedAt) " +
	                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
	        return jdbcTemplate.update(sql,
	                log.getVariantId(),
	                log.getLogType(),
	                log.getQuantity(),
	                log.getUnitCost(),
	                log.getRemaining(),
	                log.getRefOrderId(),
	                Timestamp.valueOf(log.getCreatedAt() != null ? log.getCreatedAt() : LocalDateTime.now())
	        );
	    }

	    // Cập nhật log (chỉ cập nhật quantity, unitCost, remaining)
	    public int updateLog(InventoryLog log) {
	        String sql = "UPDATE InventoryLogs SET Quantity = ?, UnitCost = ?, Remaining = ? WHERE LogID = ?";
	        return jdbcTemplate.update(sql, log.getQuantity(), log.getUnitCost(), log.getRemaining(), log.getLogId());
	    }

	    // Xóa log theo ID
	    public int deleteLog(int logId) {
	        String sql = "DELETE FROM InventoryLogs WHERE LogID = ?";
	        return jdbcTemplate.update(sql, logId);
	    }

	    // Lấy tất cả log theo variantId
	    public List<InventoryLog> findByVariantId(int variantId) {
	        String sql = "SELECT * FROM InventoryLogs WHERE VariantID = ? ORDER BY CreatedAt DESC";
	        return jdbcTemplate.query(sql, rowMapperForInventoryLog, variantId);
	    }

	    // Lấy log theo refOrderId
	    public List<InventoryLog> findByRefOrderId(int refOrderId) {
	        String sql = "SELECT * FROM InventoryLogs WHERE RefOrderID = ?";
	        return jdbcTemplate.query(sql, rowMapperForInventoryLog, refOrderId);
	    }

	    // Lấy log mới nhất của variant
	    public InventoryLog findLatestByVariantId(int variantId) {
	    	String sql = "SELECT TOP 1 * FROM InventoryLogs WHERE VariantID = ? ORDER BY CreatedAt DESC";
	        List<InventoryLog> list = jdbcTemplate.query(sql, rowMapperForInventoryLog, variantId);
	        return list.isEmpty() ? null : list.get(0);

	
	    }
	 // Lấy số lượng tồn kho mới nhất cho 1 Variant
	    public int getStock(int variantId) {
	        String sql = """
	            SELECT 
	                ISNULL(SUM(
	                    CASE 
	                        WHEN LogType = 'IMPORT' THEN Remaining
	                        ELSE 0
	                    END
	                ), 0) AS AvailableQty
	            FROM InventoryLogs
	            WHERE VariantID = ?
	        """;

	        try {
	            Integer stock = jdbcTemplate.queryForObject(sql, Integer.class, variantId);
	            return stock != null ? stock : 0;
	        } catch (Exception e) {
	            e.printStackTrace();
	            return 0;
	        }
	    }
 // Lấy log theo ID
	    public InventoryLog findById(int logId) {
	        String sql = "SELECT * FROM InventoryLogs WHERE LogID = ?";
	        List<InventoryLog> list = jdbcTemplate.query(sql, rowMapperForInventoryLog, logId);
	        

			   try {
				   return list.isEmpty() ? null : list.get(0);
				   
				} catch (Exception e) {
					// TODO: handle exception
					e.printStackTrace();
					return null;
				}
	    }

	public int getSoldQty(Long variantId) {
		String sql = """
				    SELECT ISNULL(SUM(Quantity), 0)
				    FROM InventoryLogs
				    WHERE VariantID = ?
				      AND LogType = 'EXPORT'
				""";

		Integer sold = jdbcTemplate.queryForObject(sql, Integer.class, variantId);
		
		   try {
			   return sold != null ? sold : 0;
			} catch (Exception e) {
				// TODO: handle exception
				e.printStackTrace();
				return 0;
			}
	}

	// Get all variants with product info and calculated stock from Remaining (IMPORT only)
	public List<ProductVariant> getAllVariants(Integer shopId) {

	    String sql =
	        "WITH StockCTE AS ( " +
	        "    SELECT VariantID, SUM(Remaining) AS Stock " +
	        "    FROM InventoryLogs " +
	        "    WHERE LogType = 'IMPORT' " +
	        "    GROUP BY VariantID " +
	        ") " +
	        "SELECT pv.*, p.ProductName, ISNULL(s.Stock, 0) AS CalculatedStock " +
	        "FROM ProductVariants pv " +
	        "INNER JOIN Products p ON pv.ProductID = p.ProductID " +
	        "LEFT JOIN StockCTE s ON s.VariantID = pv.VariantID " +
	        "WHERE p.ShopID = ? " +
	        "ORDER BY ISNULL(s.Stock, 0) ASC, pv.ProductID DESC";

	    try {
	        return jdbcTemplate.query(sql, variantRowMapper, shopId);
	    } catch (Exception e) {
	        e.printStackTrace();
	        return List.of();
	    }
	}


    // Get variant by ID
    public ProductVariant getVariantById(Integer variantId) {
        String sql = "SELECT pv.*, p.ProductName " +
                    "FROM ProductVariants pv " +
                    "INNER JOIN Products p ON pv.ProductID = p.ProductID " +
                    "WHERE pv.VariantID = ?";
        try {
          	 return jdbcTemplate.queryForObject(sql, variantRowMapper, variantId);
   		} catch (Exception e) {
   			// TODO: handle exception
   			e.printStackTrace();
   			return null;
   		}
      
    }

    public List<ProductVariant> getLowStockVariants(Integer shopId) {

        String sql =
            "WITH StockCTE AS ( " +
            "    SELECT il.VariantID, SUM(il.Remaining) AS Stock " +
            "    FROM InventoryLogs il " +
            "    WHERE il.LogType = 'IMPORT' " +
            "    GROUP BY il.VariantID " +
            ") " +
            "SELECT pv.*, p.ProductName, ISNULL(s.Stock, 0) AS CalculatedStock " +
            "FROM ProductVariants pv " +
            "INNER JOIN Products p ON pv.ProductID = p.ProductID " +
            "LEFT JOIN StockCTE s ON s.VariantID = pv.VariantID " +
            "WHERE p.ShopID = ? " +
            "  AND pv.Status = 1 " +
            "  AND ISNULL(s.Stock, 0) <= 5 " +
            "ORDER BY ISNULL(s.Stock, 0) ASC";

        try {
            return jdbcTemplate.query(sql, variantRowMapper, shopId);
        } catch (Exception e) {
            e.printStackTrace();
            return List.of();
        }
    }

 // Inventory statistics - calculated from Remaining of IMPORT batches
    public InventoryStats getInventoryStats(Integer shopId) {

        String sql =
            "WITH StockCTE AS ( " +
            "   SELECT pv.VariantID, " +
            "          ISNULL(SUM(il.Remaining), 0) AS Stock " +
            "   FROM ProductVariants pv " +
            "   INNER JOIN Products p ON pv.ProductID = p.ProductID " +
            "   LEFT JOIN InventoryLogs il " +
            "          ON il.VariantID = pv.VariantID " +
            "         AND il.LogType = 'IMPORT' " +
            "   WHERE p.ShopID = ? " +
            "     AND pv.Status = 1 " +
            "   GROUP BY pv.VariantID " +
            ") " +
            "SELECT " +
            "   COUNT(VariantID) AS TotalSkus, " +
            "   SUM(Stock) AS TotalStock, " +
            "   SUM(CASE WHEN Stock <= 5 AND Stock > 0 THEN 1 ELSE 0 END) AS LowStock, " +
            "   SUM(CASE WHEN Stock = 0 THEN 1 ELSE 0 END) AS OutOfStock " +
            "FROM StockCTE";

        try {
            return jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> {
                    InventoryStats i = new InventoryStats();
                    i.setTotalSkus(rs.getInt("TotalSkus"));
                    i.setTotalStock(rs.getInt("TotalStock"));
                    i.setLowStockCount(rs.getInt("LowStock"));
                    i.setOutOfStockCount(rs.getInt("OutOfStock"));
                    return i;
                },
                shopId
            );
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    // Get inventory logs with filters
    public List<InventoryLog> getInventoryLogs(Integer shopId, String logType, 
                                                String searchTerm, LocalDateTime fromDate, 
                                                LocalDateTime toDate) {
        StringBuilder sql = new StringBuilder(
            "SELECT il.*, pv.VariantName, p.ProductName " +
            "FROM InventoryLogs il " +
            "INNER JOIN ProductVariants pv ON il.VariantID = pv.VariantID " +
            "INNER JOIN Products p ON pv.ProductID = p.ProductID " +
            "WHERE p.ShopID = ?"
        );
        
        if (logType != null && !logType.equals("ALL")) {
            sql.append(" AND il.LogType = ?");
        }
        
        if (searchTerm != null && !searchTerm.isEmpty()) {
            sql.append(" AND (p.ProductName LIKE ? OR pv.VariantName LIKE ? OR il.RefOrderID LIKE ?)");
        }
        
        if (fromDate != null) {
            sql.append(" AND il.CreatedAt >= ?");
        }
        
        if (toDate != null) {
            sql.append(" AND il.CreatedAt <= ?");
        }
        
        sql.append(" ORDER BY il.CreatedAt DESC");
        
        // Build parameters list
        List<Object> params = new java.util.ArrayList<>();
        params.add(shopId);
        
        if (logType != null && !logType.equals("ALL")) {
            params.add(logType);
        }
        
        if (searchTerm != null && !searchTerm.isEmpty()) {
            String search = "%" + searchTerm + "%";
            params.add(search);
            params.add(search);
            params.add(search);
        }
        
        if (fromDate != null) {
            params.add(fromDate);
        }
        
        if (toDate != null) {
            params.add(toDate);
        }
        try {
        	return jdbcTemplate.query(sql.toString(), rowMapperForInventoryLog, params.toArray());
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return List.of();
		}
        
        
    }

    // Update stock quantity - NO LONGER NEEDED, we only insert logs
    // Keeping method for backward compatibility but it does nothing
    @Transactional
    public void updateStockQuantity(Long variantId, Integer quantity) {
        // Stock is now calculated from InventoryLogs
        // This method is deprecated but kept for compatibility
        // You can remove calls to this method
    }

    // Insert inventory log - NO need to calculate Remaining, it's computed from SUM
    @Transactional
    public void insertInventoryLog(InventoryLog log) {
        String sql = "INSERT INTO InventoryLogs (VariantID, LogType, Quantity, UnitCost, " +
                    "RefOrderID, CreatedAt, RefImportID) " +
                    "VALUES (?, ?, ?, ?, ?, GETDATE(), ?)";
        
        try {
        	jdbcTemplate.update(sql, 
                    log.getVariantId(),
                    log.getLogType(),
                    log.getQuantity(),
                    log.getUnitCost(),
                    log.getRemaining(),
                    log.getRefOrderId(),
                    log.getRefImportId()
                );
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
		}
        
    }

    // Get current stock quantity - calculated from InventoryLogs
    public Integer getCurrentStock(Long variantId) {
        String sql = "SELECT ISNULL(( " +
                    "    SELECT SUM(CASE " +
                    "        WHEN LogType = 'IMPORT' THEN Quantity " +
                    "        WHEN LogType = 'RETURN' THEN Quantity " +
                    "        WHEN LogType = 'CANCEL' THEN Quantity " +
                    "        WHEN LogType = 'EXPORT' THEN -Quantity " +
                    "        WHEN LogType = 'RESERVE' THEN -Quantity " +
                    "        ELSE 0 " +
                    "    END) " +
                    "    FROM InventoryLogs " +
                    "    WHERE VariantID = ? " +
                    "), 0) AS CurrentStock";
        try {
        	return jdbcTemplate.queryForObject(sql, Integer.class, variantId);
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return 0;
		}
        
    }

}
