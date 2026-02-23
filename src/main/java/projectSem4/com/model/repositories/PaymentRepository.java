package projectSem4.com.model.repositories;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import jakarta.annotation.PostConstruct;
import projectSem4.com.dto.OrderInfoDTO;
import projectSem4.com.dto.PaymentDTO;
import projectSem4.com.dto.PaymentDetailDTO;
import projectSem4.com.dto.PaymentStatistics;
import projectSem4.com.dto.RefundHistoryDTO;
import projectSem4.com.model.entities.Payment;
import projectSem4.com.model.modelViews.PaymentView;
import projectSem4.com.model.modelViews.RefundItemView;
import projectSem4.com.model.modelViews.RefundView;

@Repository
public class PaymentRepository {

	private final JdbcTemplate jdbcTemplate;

    public PaymentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    
    @PostConstruct
	public void logSingletonInstance() {
		System.out.println("✅ PaymentRepository initialized. hashCode: " + System.identityHashCode(this));
	}

    private final RowMapper<Payment> paymentRowMapper = new RowMapper<>() {
        @Override
        public Payment mapRow(ResultSet rs, int rowNum) throws SQLException {
            Payment p = new Payment();
            p.setPaymentId(rs.getInt("PaymentID"));
            p.setPaymentAmount(rs.getBigDecimal("PaymentAmount"));
            p.setRefundAmount(rs.getBigDecimal("RefundAmount")  == null ? BigDecimal.ZERO : rs.getBigDecimal("RefundAmount"));
            p.setPaymentMethod(rs.getString("PaymentMethod"));
            p.setStatus(rs.getInt("Status"));
            p.setTransactionCode(rs.getString("TransactionCode"));
            var paymentDate = rs.getTimestamp("PaymentDate");
            if(paymentDate != null) p.setPaymentDate(paymentDate.toLocalDateTime());
            p.setGatewayTransactionNo(rs.getString("GatewayTransactionNo"));
            p.setPaymentUrl(rs.getString("PaymentUrl"));
            Timestamp createdAt = rs.getTimestamp("CreatedAt");
            if (createdAt != null) {
                p.setCreatedAt(createdAt.toLocalDateTime());
            }

            Timestamp updatedAt = rs.getTimestamp("UpdatedAt");
            if (updatedAt != null) {
                p.setUpdatedAt(updatedAt.toLocalDateTime());
            }

            Timestamp expiredAt = rs.getTimestamp("ExpiredAt");
            if (expiredAt != null) {
                p.setExpiredAt(expiredAt.toLocalDateTime());
            } else {
                p.setExpiredAt(null); // có thể null nếu payment chưa set expire
            }
            return p;
        }
    };

    public Integer create(Payment payment) {
        String sql = """
            INSERT INTO Payments 
            (PaymentAmount, PaymentMethod, Status, TransactionCode, CreatedAt, UpdatedAt)
            VALUES (?, ?, ?, ?, SYSDATETIME(), SYSDATETIME())
            """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        try {
            jdbcTemplate.update(connection -> {
                PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
                ps.setBigDecimal(1, payment.getPaymentAmount()); // dùng BigDecimal cho chính xác tiền
                ps.setString(2, payment.getPaymentMethod());
                ps.setInt(3, payment.getStatus());
                ps.setString(4, payment.getTransactionCode());
                return ps;
            }, keyHolder);

            Number key = keyHolder.getKey();
            return key != null ? key.intValue() : null;

        } catch (DataAccessException e) {
        	e.printStackTrace();
            System.err.println("❌ Lỗi tạo Payment: " + e.getMessage());
            return null;
        }
    }

    // Tìm Payment theo ID
    public Payment findById(Long paymentId) {
        String sql = "SELECT * FROM Payments WHERE PaymentID = ?";
        try {
            List<Payment> result = jdbcTemplate.query(sql, paymentRowMapper, paymentId);
            return result.isEmpty() ? null : result.get(0);
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi tìm Payment theo ID: " + e.getMessage());
            return null;
        }
    }

    // Tìm Payment theo OrderID (có thể nhiều Payment nếu retry)
    public List<Payment> findByOrderId(String orderId) {
        String sql = "SELECT * FROM Payments WHERE OrderID = ?";
        try {
            return jdbcTemplate.query(sql, paymentRowMapper, orderId);
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi tìm Payment theo OrderID: " + e.getMessage());
            return List.of();
        }
    }
 // Tìm Payment theo OrderID (có thể nhiều Payment nếu retry)
    public Payment findByOrderIdAndPayment(String orderId) {
        String sql = "SELECT * FROM Payments as p"
        		+ " JOIN PaymentOrders as pO on pO.PaymentID = p.PaymentID"
        		+ " WHERE OrderID = ? and p.Status = 1";
        try {
        	var rs = jdbcTemplate.query(sql, paymentRowMapper, orderId);
            return rs.isEmpty() ? null : rs.get(0);
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi tìm Payment theo OrderID: " + e.getMessage());
            return null;
        }
    }

    // Tìm Payment theo TransactionCode
    public Payment findByTransactionCode(String transactionCode) {
        String sql = "SELECT * FROM Payments WHERE TransactionCode = ?";
        try {
            List<Payment> result = jdbcTemplate.query(sql, paymentRowMapper, transactionCode);
            return result.isEmpty() ? null : result.get(0);
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi tìm Payment theo TransactionCode: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    // Cập nhật trạng thái, TransactionCode và PaymentDate
    public boolean updateStatusAndTransaction(Payment payment) {
        String sql = """
            UPDATE Payments
            SET Status = ?, GatewayTransactionNo = ?, PaymentDate = ? , UpdatedAt = ?
            WHERE TransactionCode = ?
            """;
        try {
            int rows = jdbcTemplate.update(sql, payment.getStatus(), payment.getGatewayTransactionNo() == null ? null : payment.getGatewayTransactionNo(), payment.getPaymentDate(), payment.getUpdatedAt(), payment.getTransactionCode());
            return rows > 0;
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi cập nhật Payment: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    public boolean updateUrl(Payment payment) {
        String sql = """
            UPDATE Payments
            SET  PaymentUrl = ? , ExpiredAt = ? , Status = ?, UpdatedAt = ?
            WHERE TransactionCode = ?
            """;
        try {
            int rows = jdbcTemplate.update(sql,  payment.getPaymentUrl(), payment.getExpiredAt(), payment.getStatus(), payment.getUpdatedAt(), payment.getTransactionCode());
            return rows > 0;
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi cập nhật Payment: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    public boolean updateStatus(Payment payment) {
        String sql = """
            UPDATE Payments
            SET Status = ?, UpdatedAt = SYSDATETIME()
            WHERE PaymentID = ?
            """;
        try {
            int rows = jdbcTemplate.update(sql, payment.getStatus(), payment.getPaymentId());
            return rows > 0;
        } catch (DataAccessException e) {
            System.err.println("❌ Lỗi cập nhật Payment: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    public boolean updateRefundAmount(Payment payment) {
    	String sql = """
            UPDATE Payments
            SET RefundAmount = ?, UpdatedAt = SYSDATETIME(), Status = ?
            WHERE PaymentID = ? and Status = 1 
            """;
    	try {
    		int rows = jdbcTemplate.update(sql, payment.getRefundAmount(), payment.getStatus(), payment.getPaymentId());
    		return rows > 0;
    	} catch (DataAccessException e) {
    		System.err.println("❌ Lỗi cập nhật Payment: " + e.getMessage());
    		e.printStackTrace();
            return false;
        }
    }
     

    // Lấy tất cả Payment
    public List<Payment> findAll() {
        String sql = "SELECT * FROM Payments";
        try {
            return jdbcTemplate.query(sql, paymentRowMapper);
        } catch (DataAccessException e) {
        	
            System.err.println("❌ Lỗi lấy danh sách Payments: " + e.getMessage());
            e.printStackTrace();
            return List.of();
        }
    }
    
    
    public Payment findTopByOrderIdOrderByCreatedAtDesc(String orderId) {
        String sql = "SELECT TOP 1 p.*\r\n"
        		+ "FROM Payments p\r\n"
        		+ "JOIN PaymentOrders pO ON pO.PaymentID = p.PaymentID\r\n"
        		+ "WHERE pO.OrderID = ? and p.Status = 0 \r\n"
        		+ "ORDER BY p.CreatedAt DESC";
        try {
        	var result = jdbcTemplate.query(sql, paymentRowMapper, orderId);
            return result.isEmpty() ? null : result.get(0);
        } catch (Exception e) {
        	System.err.println("❌ Lỗi lấy payment mới nhất: " + e.getMessage());
        	e.printStackTrace();
            return null; // không có payment nào
        } 
    }
    public Payment findTopByOrderIdByPaid(String orderId) {
    	String sql = "SELECT TOP 1 p.*\r\n"
    			+ "FROM Payments p\r\n"
    			+ "JOIN PaymentOrders pO ON pO.PaymentID = p.PaymentID\r\n"
    			+ "WHERE pO.OrderID = ? and p.Status = 1 \r\n"
    			+ "ORDER BY p.CreatedAt DESC";
    	try {
    		var result = jdbcTemplate.query(sql, paymentRowMapper, orderId);
    		return result.isEmpty() ? null : result.get(0);
    	} catch (Exception e) {
    		System.err.println("❌ Lỗi lấy payment mới nhất: " + e.getMessage());
    		e.printStackTrace();
    		return null; // không có payment nào
    	} 
    }
    
    public Map<String, Object> filterPaymentsByAdmin(int page, int size, Integer status, String paymentMethod, String transactionCode, Date fromDate, Date toDate) {
    	Map<String, Object> res = new HashMap<>();
    	try {
    		SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
    				.withProcedureName("FilterPaymentsForAdmin")
    				.declareParameters(
    						new SqlParameter("PageIndex", Types.INTEGER),
    						new SqlParameter("PageSize", Types.INTEGER),
    						new SqlParameter("Status", Types.INTEGER),
    						new SqlParameter("TransactionCode", Types.NVARCHAR),
    						new SqlParameter("PaymentMethod", Types.NVARCHAR),
    						new SqlParameter("FromDate", Types.DATE),
    						new SqlParameter("ToDate", Types.DATE),
    						new SqlOutParameter("TotalPages", Types.INTEGER),
    						new SqlOutParameter("TotalRows", Types.INTEGER)
    						)
    				.returningResultSet("payments", new BeanPropertyRowMapper<>(PaymentView.class));
    		
    		MapSqlParameterSource params = new MapSqlParameterSource()
    				.addValue("PageIndex", page)
    				.addValue("PageSize", size)
    				.addValue("Status", status != null && !status.equals("0") ? status : null)
    				.addValue("TransactionCode", transactionCode == "" ? null : transactionCode)
    				.addValue("PaymentMethod", paymentMethod == "" ? null : paymentMethod)
    				.addValue("FromDate", fromDate != null ? new java.sql.Date(fromDate.getTime()) : null)
		    		.addValue("ToDate", toDate != null ? new java.sql.Date(toDate.getTime()) : null);
    		
    		Map<String, Object> result = call.execute(params);
    		
    		@SuppressWarnings("unchecked")
    		List<Payment> payments = (List<Payment>) result.get("payments");
    		 // 🔽 Gọi repo RefundItem để gắn vào từng Refund
				/*
				 * for (RefundView refund : payments) { List<RefundItemView> items =
				 * rIRepo.getViewAllByRefundId(refund.getRefundId());
				 * refund.setRefundItem(items); }
				 */
    		
    		res.put("payments", payments);
    		res.put("totalRows", result.get("TotalRows"));
    		res.put("totalPages", result.get("TotalPages"));
    		res.put("currentPage", page);
    		res.put("pageSize", size);
    		
    	} catch (Exception e) {
    		e.printStackTrace();
    		res = null;
    	}
    	return res;
    }
    public PaymentStatistics CalculatePaymentStatistics(Integer status, String paymentMethod, String transactionCode, Date fromDate, Date toDate) {
        try {
            SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
                    .withProcedureName("sp_CalculatePaymentStatistics")
                    .declareParameters(
                            new SqlParameter("Status", Types.INTEGER),
                            new SqlParameter("TransactionCode", Types.NVARCHAR),
                            new SqlParameter("PaymentMethod", Types.NVARCHAR),
                            new SqlParameter("FromDate", Types.DATE),
                            new SqlParameter("ToDate", Types.DATE)
                    );

            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("Status", status != null && status != 0 ? status : null)
                    .addValue("TransactionCode", (transactionCode != null && !transactionCode.isEmpty()) ? transactionCode : null)
                    .addValue("PaymentMethod", (paymentMethod != null && !paymentMethod.isEmpty()) ? paymentMethod : null)
                    .addValue("FromDate", fromDate != null ? new java.sql.Date(fromDate.getTime()) : null)
                    .addValue("ToDate", toDate != null ? new java.sql.Date(toDate.getTime()) : null);

            Map<String, Object> result = call.execute(params);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("#result-set-1");

            if(list != null && !list.isEmpty()){
                Map<String, Object> row = list.get(0);
                PaymentStatistics stat = new PaymentStatistics();
                stat.setTotalIncome((BigDecimal) row.get("totalIncome"));
                stat.setTotalRefund((BigDecimal) row.get("totalRefund"));
                stat.setTotalPending((BigDecimal) row.get("totalPending"));
                return stat;
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    public PaymentDetailDTO getPaymentDetail(Integer paymentId) {

        SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
            .withProcedureName("sp_GetPaymentDetail")
            .declareParameters(
                new SqlParameter("PaymentID", Types.INTEGER)
            )
            .returningResultSet("payment",
                new BeanPropertyRowMapper<>(PaymentDetailDTO.class))
            .returningResultSet("orders",
                new BeanPropertyRowMapper<>(OrderInfoDTO.class))
            .returningResultSet("refunds",
                new BeanPropertyRowMapper<>(RefundHistoryDTO.class));

        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("PaymentID", paymentId);

        Map<String, Object> result = call.execute(params);

        // 🔹 Result-set 1: Payment
        @SuppressWarnings("unchecked")
        List<PaymentDetailDTO> paymentList =
            (List<PaymentDetailDTO>) result.get("payment");

        if (paymentList == null || paymentList.isEmpty()) {
            return null;
        }

        PaymentDetailDTO payment = paymentList.get(0);

        // 🔹 Result-set 2: Orders
        @SuppressWarnings("unchecked")
        List<OrderInfoDTO> orders =
            (List<OrderInfoDTO>) result.get("orders");

        payment.setOrders(orders != null ? orders : new ArrayList<>());

        // 🔹 Result-set 3: Refund history
        @SuppressWarnings("unchecked")
        List<RefundHistoryDTO> refunds =
            (List<RefundHistoryDTO>) result.get("refunds");

        payment.setRefundHistory(refunds != null ? refunds : new ArrayList<>());

        return payment;
    }
}
