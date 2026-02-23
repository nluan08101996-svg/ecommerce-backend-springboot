package projectSem4.com.model.repositories;



import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

import projectSem4.com.model.entities.CommissionRateHistory;
import projectSem4.com.model.entities.Shop;

@Repository
public class CommissionRateRepository {

	@Autowired
	JdbcTemplate jdbcTemplate;
	
	private RowMapper<CommissionRateHistory> rowMapper = new RowMapper<CommissionRateHistory>() {
		
		@Override
		public CommissionRateHistory mapRow(ResultSet rs, int rowNum) throws SQLException {
			
				CommissionRateHistory history = new CommissionRateHistory();
			     history.setId(rs.getInt("ID"));
			     history.setRate(rs.getBigDecimal("Rate"));
			     history.setEffectiveFrom(rs.getTimestamp("EffectiveFrom").toLocalDateTime());
			     
			     var effectiveTo = rs.getTimestamp("EffectiveTo");
			     history.setEffectiveTo(effectiveTo != null ? effectiveTo.toLocalDateTime() : null);
			     
			     history.setNote(rs.getString("Note"));
			     history.setCreatedAt(rs.getTimestamp("CreatedAt").toLocalDateTime());
			     return history;
			
		}
	};
	

	 public BigDecimal getCurrentRate() {
	     String sql = "SELECT dbo.GetCurrentCommissionRate()";
	     return jdbcTemplate.queryForObject(sql, BigDecimal.class);
	 }
	 

	 public BigDecimal getRateAtDate(LocalDateTime date) {
	     String sql = "SELECT dbo.GetCommissionRateAtDate(?)";
	     return jdbcTemplate.queryForObject(sql, BigDecimal.class, date);
	 }

	 public Optional<CommissionRateHistory> getActiveRate() {
	     String sql = """
	         SELECT TOP 1 
	             ID, Rate, EffectiveFrom, EffectiveTo, Note, CreatedAt
	         FROM CommissionRateHistory
	         WHERE EffectiveTo IS NULL
	         ORDER BY EffectiveFrom DESC
	     """;
	     
	     List<CommissionRateHistory> results = jdbcTemplate.query(sql, rowMapper);
	     return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
	 }
	 
	 public List<CommissionRateHistory> getHistory() {
	     String sql = """
	         SELECT 
	             ID, Rate, EffectiveFrom, EffectiveTo, Note, CreatedAt
	         FROM CommissionRateHistory
	         ORDER BY EffectiveFrom DESC
	     """;
	     
	     return jdbcTemplate.query(sql, rowMapper);
	 }
	 

	 public boolean updateRate(BigDecimal newRate, String note) {
	     try {
	         // Sử dụng SimpleJdbcCall để gọi Stored Procedure
	         SimpleJdbcCall jdbcCall = new SimpleJdbcCall(jdbcTemplate)
	             .withProcedureName("UpdateCommissionRate");
	         
	         MapSqlParameterSource params = new MapSqlParameterSource()
	             .addValue("NewRate", newRate)
	             .addValue("Note", note);
	         
	         jdbcCall.execute(params);
	         return true;
	     } catch (Exception e) {
	         e.printStackTrace();
	         return false;
	     }
	 }
}
