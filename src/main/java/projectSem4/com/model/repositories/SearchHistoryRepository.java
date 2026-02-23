package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.SearchHistory;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class SearchHistoryRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final RowMapper<SearchHistory> rowMapper = (ResultSet rs, int rowNum) -> {
		SearchHistory sh = new SearchHistory();
		sh.setSearchId(rs.getInt("SearchID"));
		sh.setKeyWord(rs.getString("Keyword"));
		sh.setFilters(rs.getString("Filters"));
		sh.setResultSnapshot(rs.getString("ResultSnapshot"));

		// getObject để tránh rs.getInt trả về 0 khi NULL
		sh.setSearchCount(rs.getObject("SearchCount") == null ? null : rs.getInt("SearchCount"));

		sh.setTotalRevenue(rs.getBigDecimal("TotalRevenue"));
		sh.setReason(rs.getString("Reason"));

		Timestamp ts = rs.getTimestamp("CreatedAt");
		sh.setCreateAt(ts != null ? ts.toLocalDateTime() : null);
		return sh;
	};

	/* ========================== CREATE ========================== */

	public Integer create(SearchHistory sh) {
		final String sql = """
				    INSERT INTO SearchHistory (Keyword, Filters, ResultSnapshot, SearchCount, TotalRevenue, Reason, CreatedAt)
				    VALUES (?, ?, ?, ?, ?, ?, ?)
				""";
		try {
			KeyHolder kh = new GeneratedKeyHolder();
			int affected = jdbcTemplate.update(conn -> {
				PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
				int i = 1;

				ps.setString(i++, sh.getKeyWord());
				ps.setString(i++, sh.getFilters());
				ps.setString(i++, sh.getResultSnapshot());
				ps.setInt(i++, sh.getSearchCount() == null ? 1 : sh.getSearchCount());
				ps.setBigDecimal(i++, sh.getTotalRevenue());
				ps.setString(i++, sh.getReason());

				LocalDateTime created = (sh.getCreateAt() == null) ? LocalDateTime.now() : sh.getCreateAt();
				ps.setTimestamp(i, Timestamp.valueOf(created));

				return ps;
			}, kh);

			if (affected > 0 && kh.getKey() != null) {
				Integer id = kh.getKey().intValue();
				sh.setSearchId(id);
				return id;
			}
			return null;
		} catch (Exception e) {
			System.err.println("❌ create SearchHistory error: " + e.getMessage());
			return null;
		}
	}

	/* =========================== READ =========================== */

	public SearchHistory findById(long searchId) {
		try {
			String sql = "SELECT * FROM SearchHistory WHERE SearchID = ?";
			List<SearchHistory> list = jdbcTemplate.query(sql, rowMapper, searchId);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("❌ findById error: " + e.getMessage());
			return null;
		}
	}

	public List<SearchHistory> findAll() {
		try {
			String sql = "SELECT * FROM SearchHistory ORDER BY CreatedAt DESC";
			return jdbcTemplate.query(sql, rowMapper);
		} catch (Exception e) {
			System.err.println("❌ findAll error: " + e.getMessage());
			return List.of();
		}
	}

	/** LIKE search (phục vụ admin/search report) */
	public List<SearchHistory> findByKeywordLike(String keyword) {
		try {
			String sql = "SELECT * FROM SearchHistory WHERE Keyword LIKE ? ORDER BY CreatedAt DESC";
			return jdbcTemplate.query(sql, rowMapper, "%" + keyword + "%");
		} catch (Exception e) {
			System.err.println("❌ findByKeywordLike error: " + e.getMessage());
			return List.of();
		}
	}

	/** ✅ EXACT search (phục vụ tăng count — không dính LIKE) */
	public SearchHistory findLatestByKeywordExact(String keyword) {
		try {
			String sql = """
					    SELECT TOP 1 *
					    FROM SearchHistory
					    WHERE Keyword = ?
					    ORDER BY CreatedAt DESC
					""";
			List<SearchHistory> list = jdbcTemplate.query(sql, rowMapper, keyword);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("❌ findLatestByKeywordExact error: " + e.getMessage());
			return null;
		}
	}

	/**
	 * ✅ Lấy lịch sử recent theo user (service dùng Reason = "USER:<id>") - Order
	 * mới nhất trước
	 */
	public List<SearchHistory> findRecentByUserReason(String reason) {
		try {
			String sql = """
					    SELECT *
					    FROM SearchHistory
					    WHERE Reason = ?
					    ORDER BY CreatedAt DESC
					""";
			return jdbcTemplate.query(sql, rowMapper, reason);
		} catch (Exception e) {
			System.err.println("❌ findRecentByUserReason error: " + e.getMessage());
			return List.of();
		}
	}

	/**
	 * ✅ Top 5 keyword gần nhất (distinct theo Keyword) để show dưới search
	 * (global/guest)
	 */
	public List<SearchHistory> findTop5RecentDistinctKeywords() {
		try {
			String sql = """
					    WITH x AS (
					        SELECT *,
					               ROW_NUMBER() OVER (PARTITION BY Keyword ORDER BY CreatedAt DESC) AS rn
					        FROM SearchHistory
					        WHERE Keyword IS NOT NULL AND LTRIM(RTRIM(Keyword)) <> ''
					    )
					    SELECT TOP 5 *
					    FROM x
					    WHERE rn = 1
					    ORDER BY CreatedAt DESC
					""";
			return jdbcTemplate.query(sql, rowMapper);
		} catch (Exception e) {
			System.err.println("❌ findTop5RecentDistinctKeywords error: " + e.getMessage());
			return List.of();
		}
	}

	public int countAll() {
		try {
			Integer n = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM SearchHistory", Integer.class);
			return n == null ? 0 : n;
		} catch (Exception e) {
			System.err.println("❌ countAll error: " + e.getMessage());
			return 0;
		}
	}

	/* ========================== UPDATE ========================== */

	public int update(SearchHistory sh) {
		try {
			String sql = """
					    UPDATE SearchHistory
					       SET Keyword = ?,
					           Filters = ?,
					           ResultSnapshot = ?,
					           SearchCount = ?,
					           TotalRevenue = ?,
					           Reason = ?,
					           CreatedAt = ?
					     WHERE SearchID = ?
					""";
			LocalDateTime created = (sh.getCreateAt() == null) ? LocalDateTime.now() : sh.getCreateAt();

			return jdbcTemplate.update(sql, sh.getKeyWord(), sh.getFilters(), sh.getResultSnapshot(),
					sh.getSearchCount(), sh.getTotalRevenue(), sh.getReason(), Timestamp.valueOf(created),
					sh.getSearchId());
		} catch (Exception e) {
			System.err.println("❌ update error: " + e.getMessage());
			return 0;
		}
	}

	/**
	 * ✅ Tăng searchCount theo keyword (EXACT) — sync với service
	 * increaseSearchCount
	 */
	public void increaseCountOrCreate(String keyword) {
		if (keyword == null || keyword.isBlank())
			return;

		String kw = keyword.trim();
		SearchHistory latest = findLatestByKeywordExact(kw);

		if (latest == null) {
			SearchHistory sh = new SearchHistory();
			sh.setKeyWord(kw);
			sh.setSearchCount(1);
			sh.setCreateAt(LocalDateTime.now());
			create(sh);
		} else {
			Integer cur = latest.getSearchCount();
			latest.setSearchCount(cur == null ? 1 : cur + 1);
			latest.setCreateAt(LocalDateTime.now());
			update(latest);
		}
	}

	/* =========================== DELETE ========================== */

	public int deleteById(long searchId) {
		try {
			return jdbcTemplate.update("DELETE FROM SearchHistory WHERE SearchID = ?", searchId);
		} catch (Exception e) {
			System.err.println("❌ deleteById error: " + e.getMessage());
			return 0;
		}
	}

	public int deleteAll() {
		try {
			return jdbcTemplate.update("DELETE FROM SearchHistory");
		} catch (Exception e) {
			System.err.println("❌ deleteAll error: " + e.getMessage());
			return 0;
		}
	}

	/* ===================== CUSTOM QUERIES ======================= */

	/** Top keywords theo tổng SearchCount */
	public List<Object[]> findTopKeywords(int limit) {
		try {
			String sql = """
					    SELECT TOP(?) Keyword, SUM(ISNULL(SearchCount,0)) AS TotalSearch
					    FROM SearchHistory
					    WHERE Keyword IS NOT NULL AND LTRIM(RTRIM(Keyword)) <> ''
					    GROUP BY Keyword
					    ORDER BY TotalSearch DESC
					""";
			return jdbcTemplate.query(sql,
					(rs, i) -> new Object[] { rs.getString("Keyword"), rs.getInt("TotalSearch") }, limit);
		} catch (Exception e) {
			System.err.println("❌ findTopKeywords error: " + e.getMessage());
			return List.of();
		}
	}

	public List<SearchHistory> findByKeyword(String keyword) {
		try {
			String sql = "SELECT * FROM SearchHistory WHERE Keyword LIKE ? ORDER BY CreatedAt DESC";
			return jdbcTemplate.query(sql, rowMapper, "%" + keyword + "%");
		} catch (Exception e) {
			System.err.println("❌ findByKeyword error: " + e.getMessage());
			return List.of();
		}
	}

}
