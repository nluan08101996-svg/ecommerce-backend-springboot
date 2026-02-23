package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import projectSem4.com.model.entities.NotificationTemplate;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Repository
public class NotificationTemplateRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final RowMapper<NotificationTemplate> mapper = new RowMapper<NotificationTemplate>() {
		@Override
		public NotificationTemplate mapRow(ResultSet rs, int rowNum) throws SQLException {
			NotificationTemplate t = new NotificationTemplate();

			// ⚠️ Tên field trong entity của bạn đang là templateId (theo
			// controller/service)
			t.setTemplateId(rs.getInt("TemplateID"));
			t.setCode(rs.getString("Code"));
			t.setTitle(rs.getString("Title"));
			t.setContent(rs.getString("Content"));
			t.setRedirectUrl(rs.getString("RedirectUrl"));
			t.setType(rs.getObject("Type") == null ? null : rs.getInt("Type"));
			t.setActive(rs.getObject("Active") != null && rs.getBoolean("Active"));

			// Nếu entity có createdAt thì mở lại
			// Timestamp ts = rs.getTimestamp("CreatedAt");
			// if (ts != null) t.setCreatedAt(ts.toLocalDateTime());

			return t;
		}
	};

	/* ================== CREATE ================== */
	public Integer createReturningId(NotificationTemplate tpl) {
		String sql = "" + "INSERT INTO NotificationTemplates (Code, Title, Content, RedirectUrl, Type, Active"
		// + ", CreatedAt" // nếu bạn có cột CreatedAt và muốn set thủ công
				+ ") " + "VALUES (?, ?, ?, ?, ?, ?"
				// + ", GETDATE()"
				+ ")";

		KeyHolder keyHolder = new GeneratedKeyHolder();

		int affected = jdbcTemplate.update(connection -> {
			PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
			ps.setString(1, tpl.getCode());
			ps.setString(2, tpl.getTitle());
			ps.setString(3, tpl.getContent());
			ps.setString(4, tpl.getRedirectUrl());
			if (tpl.getType() == null)
				ps.setObject(5, null);
			else
				ps.setInt(5, tpl.getType());
			ps.setBoolean(6, Boolean.TRUE.equals(tpl.getActive()));
			return ps;
		}, keyHolder);

		if (affected <= 0)
			return null;
		Number key = keyHolder.getKey();
		return (key == null) ? null : key.intValue();
	}

	/* ================== EXISTS ================== */
	public boolean existsByCode(String code) {
		String sql = "SELECT COUNT(1) FROM NotificationTemplates WHERE Code = ?";
		Integer c = jdbcTemplate.queryForObject(sql, Integer.class, code);
		return c != null && c > 0;
	}

	public boolean existsByCodeExceptId(String code, Integer templateId) {
		String sql = "SELECT COUNT(1) FROM NotificationTemplates WHERE Code = ? AND TemplateID <> ?";
		Integer c = jdbcTemplate.queryForObject(sql, Integer.class, code, templateId);
		return c != null && c > 0;
	}

	/* ================== READ ================== */
	public NotificationTemplate findById(Integer id) {
		String sql = "SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active"
				// + ", CreatedAt"
				+ " FROM NotificationTemplates WHERE TemplateID = ?";
		List<NotificationTemplate> list = jdbcTemplate.query(sql, mapper, id);
		return list.isEmpty() ? null : list.get(0);
	}

	public List<NotificationTemplate> findAll() {
		String sql = "SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active"
				// + ", CreatedAt"
				+ " FROM NotificationTemplates ORDER BY TemplateID DESC";
		return jdbcTemplate.query(sql, mapper);
	}

	/**
	 * page là 1-based SQL Server paging: OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
	 */
	public List<NotificationTemplate> findAllPaged(int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);
		int offset = (p - 1) * s;

		String sql = "SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active"
				// + ", CreatedAt"
				+ " FROM NotificationTemplates " + " ORDER BY TemplateID DESC "
				+ " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

		return jdbcTemplate.query(sql, mapper, offset, s);
	}

	/* ================== SEARCH + COUNT ================== */
	public List<NotificationTemplate> searchTemplates(String keyword, Integer type, Boolean active, Integer month,
			int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);
		int offset = (p - 1) * s;

		StringBuilder sql = new StringBuilder();
		List<Object> params = new ArrayList<>();

		sql.append("SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active");
		// sql.append(", CreatedAt");
		sql.append(" FROM NotificationTemplates WHERE 1=1 ");

		// keyword (search nhiều cột)
		if (keyword != null && !keyword.isBlank()) {
			sql.append(" AND (Code LIKE ? OR Title LIKE ? OR Content LIKE ? OR RedirectUrl LIKE ?) ");
			String like = "%" + keyword.trim() + "%";
			params.add(like);
			params.add(like);
			params.add(like);
			params.add(like);
		}

		// type
		if (type != null) {
			sql.append(" AND Type = ? ");
			params.add(type);
		}

		// active
		if (active != null) {
			sql.append(" AND Active = ? ");
			params.add(active ? 1 : 0); // SQL Server BIT ok với 0/1
		}

		// ✅ month filter (CreatedAt)
		// ⚠️ Nếu bảng bạn KHÔNG có cột CreatedAt => XÓA BLOCK NÀY
		if (month != null && month >= 1 && month <= 12) {
			sql.append(" AND MONTH(CreatedAt) = ? ");
			params.add(month);
		}

		sql.append(" ORDER BY TemplateID DESC ");
		sql.append(" OFFSET ? ROWS FETCH NEXT ? ROWS ONLY ");
		params.add(offset);
		params.add(s);

		return jdbcTemplate.query(sql.toString(), mapper, params.toArray());
	}

	public Integer countTemplates(String keyword, Integer type, Boolean active, Integer month) {
		StringBuilder sql = new StringBuilder();
		List<Object> params = new ArrayList<>();

		sql.append("SELECT COUNT(1) FROM NotificationTemplates WHERE 1=1 ");

		if (keyword != null && !keyword.isBlank()) {
			sql.append(" AND (Code LIKE ? OR Title LIKE ? OR Content LIKE ? OR RedirectUrl LIKE ?) ");
			String like = "%" + keyword.trim() + "%";
			params.add(like);
			params.add(like);
			params.add(like);
			params.add(like);
		}

		if (type != null) {
			sql.append(" AND Type = ? ");
			params.add(type);
		}

		if (active != null) {
			sql.append(" AND Active = ? ");
			params.add(active ? 1 : 0);
		}

		// ✅ month filter (CreatedAt)
		// ⚠️ Nếu bảng bạn KHÔNG có cột CreatedAt => XÓA BLOCK NÀY
		if (month != null && month >= 1 && month <= 12) {
			sql.append(" AND MONTH(CreatedAt) = ? ");
			params.add(month);
		}

		Integer c = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
		return (c == null) ? 0 : c;
	}

	/* ================== UPDATE ================== */
	public boolean updateTemplateBoolean(NotificationTemplate tpl) {
		String sql = "" + "UPDATE NotificationTemplates SET " + " Code = ?, " + " Title = ?, " + " Content = ?, "
				+ " RedirectUrl = ?, " + " Type = ?, " + " Active = ? " + " WHERE TemplateID = ?";

		int affected = jdbcTemplate.update(sql, tpl.getCode(), tpl.getTitle(), tpl.getContent(), tpl.getRedirectUrl(),
				tpl.getType(), Boolean.TRUE.equals(tpl.getActive()) ? 1 : 0, tpl.getTemplateId());

		return affected > 0;
	}

	/* ================== DELETE ================== */
	public boolean deleteByIdBoolean(Integer id) {
		String sql = "DELETE FROM NotificationTemplates WHERE TemplateID = ?";
		int affected = jdbcTemplate.update(sql, id);
		return affected > 0;
	}

	/* ================== FIND BY CODE ================== */
	public NotificationTemplate findByCode(String code) {
		if (code == null || code.isBlank())
			return null;

		String sql = "SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active"
				// + ", CreatedAt"
				+ " FROM NotificationTemplates WHERE Code = ?";

		List<NotificationTemplate> list = jdbcTemplate.query(sql, mapper, code.trim());
		return list.isEmpty() ? null : list.get(0);
	}

	/** (Optional) chỉ lấy template đang Active */
	public NotificationTemplate findByCodeActive(String code) {
		if (code == null || code.isBlank())
			return null;

		String sql = "SELECT TemplateID, Code, Title, Content, RedirectUrl, Type, Active"
				// + ", CreatedAt"
				+ " FROM NotificationTemplates WHERE Code = ? AND Active = 1";

		List<NotificationTemplate> list = jdbcTemplate.query(sql, mapper, code.trim());
		return list.isEmpty() ? null : list.get(0);
	}

}
