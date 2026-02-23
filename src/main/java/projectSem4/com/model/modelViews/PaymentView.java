package projectSem4.com.model.modelViews;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class PaymentView {
	private int paymentId; 
	private BigDecimal paymentAmount = BigDecimal.ZERO;
	private LocalDateTime paymentDate;
	private String paymentMethod;
	private int status;
	private BigDecimal refundAmount = BigDecimal.ZERO;
	private String transactionCode;
    private String gatewayTransactionNo; 
    private String paymentUrl;
    private LocalDateTime ExpiredAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;
	private Integer orderCount;
	
	public PaymentView() {}
	public PaymentView(int paymentId, BigDecimal paymentAmount, LocalDateTime paymentDate, String paymentMethod,
			int status, BigDecimal refundAmount, String transactionCode, String gatewayTransactionNo, String paymentUrl,
			LocalDateTime expiredAt, LocalDateTime createdAt, LocalDateTime updatedAt, Integer orderCount) {
		super();
		this.paymentId = paymentId;
		this.paymentAmount = paymentAmount;
		this.paymentDate = paymentDate;
		this.paymentMethod = paymentMethod;
		this.status = status;
		this.refundAmount = refundAmount;
		this.transactionCode = transactionCode;
		this.gatewayTransactionNo = gatewayTransactionNo;
		this.paymentUrl = paymentUrl;
		ExpiredAt = expiredAt;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.orderCount = orderCount;
	}
	public int getPaymentId() {
		return paymentId;
	}
	public void setPaymentId(int paymentId) {
		this.paymentId = paymentId;
	}
	public BigDecimal getPaymentAmount() {
		return paymentAmount;
	}
	public void setPaymentAmount(BigDecimal paymentAmount) {
		this.paymentAmount = paymentAmount;
	}
	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}
	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}
	public String getPaymentMethod() {
		return paymentMethod;
	}
	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}
	public int getStatus() {
		return status;
	}
	public void setStatus(int status) {
		this.status = status;
	}
	public BigDecimal getRefundAmount() {
		return refundAmount;
	}
	public void setRefundAmount(BigDecimal refundAmount) {
		this.refundAmount = refundAmount;
	}
	public String getTransactionCode() {
		return transactionCode;
	}
	public void setTransactionCode(String transactionCode) {
		this.transactionCode = transactionCode;
	}
	public String getGatewayTransactionNo() {
		return gatewayTransactionNo;
	}
	public void setGatewayTransactionNo(String gatewayTransactionNo) {
		this.gatewayTransactionNo = gatewayTransactionNo;
	}
	public String getPaymentUrl() {
		return paymentUrl;
	}
	public void setPaymentUrl(String paymentUrl) {
		this.paymentUrl = paymentUrl;
	}
	public LocalDateTime getExpiredAt() {
		return ExpiredAt;
	}
	public void setExpiredAt(LocalDateTime expiredAt) {
		ExpiredAt = expiredAt;
	}
	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}
	public Integer getOrderCount() {
		return orderCount;
	}
	public void setOrderCount(Integer orderCount) {
		this.orderCount = orderCount;
	}
	@Override
	public String toString() {
		return "PaymentView [paymentId=" + paymentId + ", paymentAmount=" + paymentAmount + ", paymentDate="
				+ paymentDate + ", paymentMethod=" + paymentMethod + ", status=" + status + ", refundAmount="
				+ refundAmount + ", transactionCode=" + transactionCode + ", gatewayTransactionNo="
				+ gatewayTransactionNo + ", paymentUrl=" + paymentUrl + ", ExpiredAt=" + ExpiredAt + ", createdAt="
				+ createdAt + ", updatedAt=" + updatedAt + ", orderCount=" + orderCount + "]";
	}
	
	
	
	
	
}
