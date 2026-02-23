package projectSem4.com.model.repositories;


import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import projectSem4.com.model.entities.ShopStat;

@Repository
public class ShopstatRepository {
	@Autowired
	private JdbcTemplate jdbcTemplate;
	
	private RowMapper<ShopStat> rowmapperForShopStat = new RowMapper<ShopStat>() {
		
		@Override
		public ShopStat mapRow(ResultSet rs, int rowNum) throws SQLException {
			var s = new ShopStat(
						rs.getInt("ShopStatId"),
						rs.getInt("ShopId"),
						rs.getInt("Year"),
						rs.getInt("Week"),
						rs.getInt("Month"),
						rs.getString("PeriodType"),
						rs.getBigDecimal("TotalRevenue"),
						rs.getBigDecimal("FlashSaleRevenue"),
						rs.getInt("OrderCount"),
						LocalDateTime.parse(rs.getDate(rowNum).toString()) 
					);
					
			return s;
		}
		
		
		
	};
	
	 /**
     * Thống kê theo tháng
     */
    public ShopStat findMonthlyStat(Integer shopId, int year, int month) {
        String sql = """
            SELECT *
            FROM ShopStats
            WHERE ShopID = ?
              AND Year = ?
              AND Month = ?
              AND PeriodType = 'MONTH'
        """;

        try {
            return jdbcTemplate.queryForObject(
                    sql,
                    rowmapperForShopStat,
                    shopId, year, month
            );
        } catch (EmptyResultDataAccessException e) {
            return null; // không có dữ liệu
        } catch (Exception e) {
            throw new RuntimeException("Error fetching monthly shop stats", e);
        }
    }

    /**
     * Thống kê theo tuần
     */
    public ShopStat findWeeklyStat(Integer shopId, int year, int week) {
        String sql = """
            SELECT *
            FROM ShopStats
            WHERE ShopID = ?
              AND Year = ?
              AND Week = ?
              AND PeriodType = 'WEEK'
        """;

        try {
            return jdbcTemplate.queryForObject(
                    sql,
                    rowmapperForShopStat,
                    shopId, year, week
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        } catch (Exception e) {
            throw new RuntimeException("Error fetching weekly shop stats", e);
        }
    }

    /**
     * Thống kê theo khoảng thời gian (UpdatedAt)
     */
    public List<ShopStat> findByDateRange(
            Integer shopId,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {
        String sql = """
            SELECT *
            FROM ShopStats
            WHERE ShopID = ?
              AND UpdatedAt BETWEEN ? AND ?
            ORDER BY UpdatedAt DESC
        """;

        try {
            return jdbcTemplate.query(
                    sql,
                    rowmapperForShopStat,
                    shopId, startDate, endDate
            );
        } catch (Exception e) {
            throw new RuntimeException("Error fetching shop stats by date range", e);
        }
    }
    /**
     * Thống kê theo năm
     */
    public ShopStat findYearlyStat(Integer shopId, int year) {
        String sql = """
            SELECT *
            FROM ShopStats
            WHERE ShopID = ?
              AND Year = ?
              AND PeriodType = 'YEAR'
        """;

        try {
            return jdbcTemplate.queryForObject(
                    sql,
                    rowmapperForShopStat,
                    shopId, year
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        } catch (Exception e) {
            throw new RuntimeException("Error fetching yearly shop stats", e);
        }
    }
}
