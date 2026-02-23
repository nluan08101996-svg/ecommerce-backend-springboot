package projectSem4.com.model.repositories;


import projectSem4.com.dto.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Repository
public class AnalyticsRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ==================== OVERVIEW STATISTICS ====================
    
    public BigDecimal getTotalRevenue(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT ISNULL(SUM(TotalAmount), 0) FROM Orders " +
                    "WHERE Status = 5 AND OrderDate BETWEEN ? AND ?";
        
        try {
       	 return jdbcTemplate.queryForObject(sql, BigDecimal.class, startDate, endDate);
		} catch (Exception e) {
			
			return BigDecimal.ZERO;
		}
    }

    public BigDecimal getPlatformCommission(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT ISNULL(SUM(CommissionAmount), 0) FROM PlatformEarnings pe " +
                    "INNER JOIN Orders o ON pe.OrderID = o.OrderID " +
                    "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ?";
       
try {
        	 return jdbcTemplate.queryForObject(sql, BigDecimal.class, startDate, endDate);
		} catch (Exception e) {
			
			return BigDecimal.ZERO;
		}
    }

    public Long getTotalOrders(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT COUNT(*) FROM Orders WHERE OrderDate BETWEEN ? AND ?";
       
try {
        	 return jdbcTemplate.queryForObject(sql, Long.class, startDate, endDate);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getCompletedOrders(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT COUNT(*) FROM Orders WHERE Status = 5 AND OrderDate BETWEEN ? AND ?";
        
try {
        	return jdbcTemplate.queryForObject(sql, Long.class, startDate, endDate);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getCancelledOrders(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT COUNT(*) FROM Orders WHERE Status IN (6, 7) AND OrderDate BETWEEN ? AND ?";
       
        try {
        	 return jdbcTemplate.queryForObject(sql, Long.class, startDate, endDate);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getTotalUsers() {
        String sql = "SELECT COUNT(*) FROM Users WHERE Status = 1";
        
        try {
        	
        	return jdbcTemplate.queryForObject(sql, Long.class);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getNewUsers(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT COUNT(*) FROM Users WHERE CreatedAt BETWEEN ? AND ?";
        
        try {
        	return jdbcTemplate.queryForObject(sql, Long.class, startDate, endDate);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getTotalShops() {
        String sql = "SELECT COUNT(*) FROM Shops WHERE Status = 1";
        
        try {
        	return jdbcTemplate.queryForObject(sql, Long.class);
		} catch (Exception e) {
			
			return 0L;
		}
    }

    public Long getActiveShops(LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT COUNT(DISTINCT ShopID) FROM Orders WHERE OrderDate BETWEEN ? AND ?";
        try {
        	return jdbcTemplate.queryForObject(sql, Long.class, startDate, endDate);
		} catch (Exception e) {
			
			return 0L;
		}
        
    }

    // ==================== REVENUE CHART DATA ====================
    
    public List<RevenueChartData> getRevenueByDay(LocalDate startDate, LocalDate endDate) {
        String sql = 
            "SELECT CONVERT(VARCHAR, OrderDate, 23) AS Period, " +
            "       SUM(TotalAmount) AS Revenue, " +
            "       SUM(pe.CommissionAmount) AS Commission, " +
            "       COUNT(*) AS OrderCount " +
            "FROM Orders o " +
            "LEFT JOIN PlatformEarnings pe ON o.OrderID = pe.OrderID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY CONVERT(VARCHAR, OrderDate, 23) " +
            "ORDER BY Period";
        
       
        try {
        	 return jdbcTemplate.query(sql, new RevenueChartRowMapper(), startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    public List<RevenueChartData> getRevenueByWeek(LocalDate startDate, LocalDate endDate) {
        String sql = 
            "SELECT 'Week ' + CAST(DATEPART(WEEK, OrderDate) AS VARCHAR) AS Period, " +
            "       SUM(TotalAmount) AS Revenue, " +
            "       SUM(pe.CommissionAmount) AS Commission, " +
            "       COUNT(*) AS OrderCount " +
            "FROM Orders o " +
            "LEFT JOIN PlatformEarnings pe ON o.OrderID = pe.OrderID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY DATEPART(WEEK, OrderDate) " +
            "ORDER BY DATEPART(WEEK, OrderDate)";
        
       
        try {
        	 return jdbcTemplate.query(sql, new RevenueChartRowMapper(), startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    public List<RevenueChartData> getRevenueByMonth(LocalDate startDate, LocalDate endDate) {
        String sql = 
            "SELECT FORMAT(OrderDate, 'yyyy-MM') AS Period, " +
            "       SUM(TotalAmount) AS Revenue, " +
            "       SUM(pe.CommissionAmount) AS Commission, " +
            "       COUNT(*) AS OrderCount " +
            "FROM Orders o " +
            "LEFT JOIN PlatformEarnings pe ON o.OrderID = pe.OrderID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY FORMAT(OrderDate, 'yyyy-MM') " +
            "ORDER BY Period";
        
        try {
        	return jdbcTemplate.query(sql, new RevenueChartRowMapper(), startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
        
    }

    // ==================== TOP PERFORMERS ====================
    
    public List<TopProduct> getTopProducts(LocalDate startDate, LocalDate endDate, int limit) {
        String sql = 
            "SELECT TOP (?) " +
            "    p.ProductID, " +
            "    p.ProductName, " +
            "    s.ShopName, " +
            "    SUM(oi.Quantity) AS SoldQuantity, " +
            "    SUM(oi.FinalPrice) AS Revenue, " +
            "    p.Image AS ImageUrl " +
            "FROM OrderItems oi " +
            "INNER JOIN Orders o ON oi.OrderID = o.OrderID " +
            "INNER JOIN ProductVariants pv ON oi.ProductVariantID = pv.VariantID " +
            "INNER JOIN Products p ON pv.ProductID = p.ProductID " +
            "INNER JOIN Shops s ON p.ShopID = s.ShopID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY p.ProductID, p.ProductName, s.ShopName, p.Image " +
            "ORDER BY Revenue DESC";
        
        
        try {
        	return jdbcTemplate.query(sql, new TopProductRowMapper(), limit, startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    public List<TopShop> getTopShops(LocalDate startDate, LocalDate endDate, int limit) {
        String sql = 
            "SELECT TOP (?) " +
            "    s.ShopID, " +
            "    s.ShopName, " +
            "    COUNT(o.OrderID) AS TotalOrders, " +
            "    SUM(o.TotalAmount) AS Revenue, " +
            "    s.Rating AS AvgRating, " +
            "    s.LogoURL " +
            "FROM Shops s " +
            "INNER JOIN Orders o ON s.ShopID = o.ShopID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY s.ShopID, s.ShopName, s.Rating, s.LogoURL " +
            "ORDER BY Revenue DESC";
        
        
        try {
        	
        	return jdbcTemplate.query(sql, new TopShopRowMapper(), limit, startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    public List<TopCategory> getTopCategories(LocalDate startDate, LocalDate endDate, int limit) {
        String sql = 
            "SELECT TOP (?) " +
            "    c.CategoryID, " +
            "    c.CategoryName, " +
            "    COUNT(DISTINCT p.ProductID) AS TotalProducts, " +
            "    COUNT(DISTINCT o.OrderID) AS TotalOrders, " +
            "    SUM(o.TotalAmount) AS Revenue " +
            "FROM Categories c " +
            "INNER JOIN Products p ON c.CategoryID = p.CategoryID " +
            "INNER JOIN ProductVariants pv ON p.ProductID = pv.ProductID " +
            "INNER JOIN OrderItems oi ON pv.VariantID = oi.ProductVariantID " +
            "INNER JOIN Orders o ON oi.OrderID = o.OrderID " +
            "WHERE o.Status = 5 AND o.OrderDate BETWEEN ? AND ? " +
            "GROUP BY c.CategoryID, c.CategoryName " +
            "ORDER BY Revenue DESC";
        
        
        try {
        	
        	return jdbcTemplate.query(sql, new TopCategoryRowMapper(), limit, startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    // ==================== SEARCH ANALYTICS ====================
    
    public List<SearchKeyword> getTopSearchKeywords(LocalDate startDate, LocalDate endDate, int limit) {
        String sql = 
            "SELECT TOP (?) " +
            "    sh.Keyword, " +
            "    sh.SearchCount, " +
            "    ISNULL(sh.TotalRevenue, 0) AS TotalRevenue, " +
            "    CASE " +
            "        WHEN sh.SearchCount > 0 THEN " +
            "            CAST(COUNT(DISTINCT o.OrderID) AS FLOAT) / sh.SearchCount * 100 " +
            "        ELSE 0 " +
            "    END AS ConversionRate " +
            "FROM SearchHistory sh " +
            "LEFT JOIN AnalyticsEvents ae ON sh.Keyword = ae.SearchKeyword " +
            "LEFT JOIN Orders o ON ae.UserID = o.BuyerID " +
            "    AND o.OrderDate >= sh.CreatedAt " +
            "    AND o.OrderDate <= DATEADD(DAY, 1, sh.CreatedAt) " +
            "WHERE sh.CreatedAt BETWEEN ? AND ? " +
            "GROUP BY sh.Keyword, sh.SearchCount, sh.TotalRevenue " +
            "ORDER BY sh.SearchCount DESC";
        
        
        try {
        	
        	return jdbcTemplate.query(sql, new SearchKeywordRowMapper(), limit, startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
    }

    // ==================== USER GROWTH ====================
    
    public List<UserGrowthData> getUserGrowthByMonth(LocalDate startDate, LocalDate endDate) {

        String sql =
            "WITH monthly AS ( " +
            "   SELECT " +
            "       DATEFROMPARTS(YEAR(CreatedAt), MONTH(CreatedAt), 1) AS PeriodDate, " +
            "       COUNT(*) AS NewUsers " +
            "   FROM Users " +
            "   WHERE CreatedAt BETWEEN ? AND ? " +
            "   GROUP BY YEAR(CreatedAt), MONTH(CreatedAt) " +
            ") " +
            "SELECT " +
            "   FORMAT(PeriodDate, 'yyyy-MM') AS Period, " +
            "   NewUsers, " +
            "   0 AS ActiveUsers, " +
            "   SUM(NewUsers) OVER ( " +
            "       ORDER BY PeriodDate " +
            "       ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW " +
            "   ) AS TotalUsers " +
            "FROM monthly " +
            "ORDER BY PeriodDate";
        try {
        	return jdbcTemplate.query(sql, new UserGrowthRowMapper(), startDate, endDate);
		} catch (Exception e) {
			
			return List.of();
		}
        

        
    }

    // ==================== ORDER STATUS BREAKDOWN ====================
    
    public OrderStatusBreakdown getOrderStatusBreakdown(LocalDate startDate, LocalDate endDate) {
        String sql = 
            "SELECT " +
            "    SUM(CASE WHEN Status = 1 THEN 1 ELSE 0 END) AS Pending, " +
            "    SUM(CASE WHEN Status = 2 THEN 1 ELSE 0 END) AS Confirmed, " +
            "    SUM(CASE WHEN Status IN (3, 4) THEN 1 ELSE 0 END) AS Shipping, " +
            "    SUM(CASE WHEN Status = 5 THEN 1 ELSE 0 END) AS Completed, " +
            "    SUM(CASE WHEN Status = 6 THEN 1 ELSE 0 END) AS Cancelled, " +
            "    SUM(CASE WHEN Status = 7 THEN 1 ELSE 0 END) AS Refunded " +
            "FROM Orders " +
            "WHERE OrderDate BETWEEN ? AND ?";
        
        
        try {
        	return jdbcTemplate.queryForObject(sql, new OrderStatusBreakdownRowMapper(), startDate, endDate);
		} catch (Exception e) {
			
			return null;
		}
    }

    // ==================== ROW MAPPERS ====================
    
    private static class RevenueChartRowMapper implements RowMapper<RevenueChartData> {
        @Override
        public RevenueChartData mapRow(ResultSet rs, int rowNum) throws SQLException {
            RevenueChartData data = new RevenueChartData();
            data.setPeriod(rs.getString("Period"));
            data.setRevenue(rs.getBigDecimal("Revenue"));
            data.setCommission(rs.getBigDecimal("Commission"));
            data.setOrderCount(rs.getLong("OrderCount"));
            return data;
        }
    }

    private static class TopProductRowMapper implements RowMapper<TopProduct> {
        @Override
        public TopProduct mapRow(ResultSet rs, int rowNum) throws SQLException {
            TopProduct product = new TopProduct();
            product.setProductId(rs.getInt("ProductID"));
            product.setProductName(rs.getString("ProductName"));
            product.setShopName(rs.getString("ShopName"));
            product.setSoldQuantity(rs.getInt("SoldQuantity"));
            product.setRevenue(rs.getBigDecimal("Revenue"));
            product.setImageUrl(rs.getString("ImageUrl"));
            return product;
        }
    }

    private static class TopShopRowMapper implements RowMapper<TopShop> {
        @Override
        public TopShop mapRow(ResultSet rs, int rowNum) throws SQLException {
            TopShop shop = new TopShop();
            shop.setShopId(rs.getInt("ShopID"));
            shop.setShopName(rs.getString("ShopName"));
            shop.setTotalOrders(rs.getLong("TotalOrders"));
            shop.setRevenue(rs.getBigDecimal("Revenue"));
            shop.setAvgRating(rs.getBigDecimal("AvgRating"));
            shop.setLogoUrl(rs.getString("LogoURL"));
            return shop;
        }
    }

    private static class TopCategoryRowMapper implements RowMapper<TopCategory> {
        @Override
        public TopCategory mapRow(ResultSet rs, int rowNum) throws SQLException {
            TopCategory category = new TopCategory();
            category.setCategoryId(rs.getInt("CategoryID"));
            category.setCategoryName(rs.getString("CategoryName"));
            category.setTotalProducts(rs.getLong("TotalProducts"));
            category.setTotalOrders(rs.getLong("TotalOrders"));
            category.setRevenue(rs.getBigDecimal("Revenue"));
            return category;
        }
    }

    private static class SearchKeywordRowMapper implements RowMapper<SearchKeyword> {
        @Override
        public SearchKeyword mapRow(ResultSet rs, int rowNum) throws SQLException {
            SearchKeyword keyword = new SearchKeyword();
            keyword.setKeyword(rs.getString("Keyword"));
            keyword.setSearchCount(rs.getInt("SearchCount"));
            keyword.setTotalRevenue(rs.getBigDecimal("TotalRevenue"));
            keyword.setConversionRate(rs.getDouble("ConversionRate"));
            return keyword;
        }
    }

    private static class UserGrowthRowMapper implements RowMapper<UserGrowthData> {
        @Override
        public UserGrowthData mapRow(ResultSet rs, int rowNum) throws SQLException {
            UserGrowthData data = new UserGrowthData();
            data.setPeriod(rs.getString("Period"));
            data.setNewUsers(rs.getLong("NewUsers"));
            data.setActiveUsers(rs.getLong("ActiveUsers"));
            data.setTotalUsers(rs.getLong("TotalUsers"));
            return data;
        }
    }

    private static class OrderStatusBreakdownRowMapper implements RowMapper<OrderStatusBreakdown> {
        @Override
        public OrderStatusBreakdown mapRow(ResultSet rs, int rowNum) throws SQLException {
            OrderStatusBreakdown breakdown = new OrderStatusBreakdown();
            breakdown.setPending(rs.getLong("Pending"));
            breakdown.setConfirmed(rs.getLong("Confirmed"));
            breakdown.setShipping(rs.getLong("Shipping"));
            breakdown.setCompleted(rs.getLong("Completed"));
            breakdown.setCancelled(rs.getLong("Cancelled"));
            breakdown.setRefunded(rs.getLong("Refunded"));
            return breakdown;
        }
    }
}
