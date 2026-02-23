package projectSem4.com.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RefundHistoryDTO {
	private Integer refundId; 
	private String orderId;
    private BigDecimal amount;
    private String reason;
    private String refundStatus;
    private String refundDate;
    private LocalDateTime processDate;
    
    
    public RefundHistoryDTO() {}
	public RefundHistoryDTO(Integer refundId, String orderId, BigDecimal amount, String reason, String refundStatus,
			String refundDate, LocalDateTime processDate) {
		super();
		this.refundId = refundId;
		this.orderId = orderId;
		this.amount = amount;
		this.reason = reason;
		this.refundStatus = refundStatus;
		this.refundDate = refundDate;
		this.processDate = processDate;
	}



	public Integer getRefundId() {
		return refundId;
	}
	public void setRefundId(Integer refundId) {
		this.refundId = refundId;
	}
	public String getOrderId() {
		return orderId;
	}
	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}
	public BigDecimal getAmount() {
		return amount;
	}
	public void setAmount(BigDecimal amount) {
		this.amount = amount;
	}
	public String getReason() {
		return reason;
	}
	public void setReason(String reason) {
		this.reason = reason;
	}
	public String getRefundStatus() {
		return refundStatus;
	}
	public void setRefundStatus(String refundStatus) {
		this.refundStatus = refundStatus;
	}
	public String getRefundDate() {
		return refundDate;
	}
	public void setRefundDate(String refundDate) {
		this.refundDate = refundDate;
	}
	public LocalDateTime getProcessDate() {
		return processDate;
	}
	public void setProcessDate(LocalDateTime processDate) {
		this.processDate = processDate;
	}
	@Override
	public String toString() {
		return "RefundHistoryDTO [refundId=" + refundId + ", orderId=" + orderId + ", amount=" + amount + ", reason="
				+ reason + ", refundStatus=" + refundStatus + ", refundDate=" + refundDate + ", processDate="
				+ processDate + "]";
	}
    
    
}
