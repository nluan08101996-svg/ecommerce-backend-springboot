package projectSem4.com.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentDTO {
	private Integer paymentID;
    private String transactionCode;
    private String paymentMethod;
    private BigDecimal paymentAmount;
    private BigDecimal refundAmount;
    private Integer status;
    private LocalDateTime paymentDate;
    private Integer orderCount;
	
    public PaymentDTO() {}
    public PaymentDTO(Integer paymentID, String transactionCode, String paymentMethod, BigDecimal paymentAmount,
			BigDecimal refundAmount, Integer status, LocalDateTime paymentDate, Integer orderCount) {
		super();
		this.paymentID = paymentID;
		this.transactionCode = transactionCode;
		this.paymentMethod = paymentMethod;
		this.paymentAmount = paymentAmount;
		this.refundAmount = refundAmount;
		this.status = status;
		this.paymentDate = paymentDate;
		this.orderCount = orderCount;
	}


	public Integer getPaymentID() {
		return paymentID;
	}
	public void setPaymentID(Integer paymentID) {
		this.paymentID = paymentID;
	}
	public String getTransactionCode() {
		return transactionCode;
	}
	public void setTransactionCode(String transactionCode) {
		this.transactionCode = transactionCode;
	}
	public String getPaymentMethod() {
		return paymentMethod;
	}
	public void setPaymentMethod(String paymentMethod) {
		this.paymentMethod = paymentMethod;
	}
	public BigDecimal getPaymentAmount() {
		return paymentAmount;
	}
	public void setPaymentAmount(BigDecimal paymentAmount) {
		this.paymentAmount = paymentAmount;
	}
	public BigDecimal getRefundAmount() {
		return refundAmount;
	}
	public void setRefundAmount(BigDecimal refundAmount) {
		this.refundAmount = refundAmount;
	}
	public Integer getStatus() {
		return status;
	}
	public void setStatus(Integer status) {
		this.status = status;
	}
	public LocalDateTime getPaymentDate() {
		return paymentDate;
	}
	public void setPaymentDate(LocalDateTime paymentDate) {
		this.paymentDate = paymentDate;
	}
	public Integer getOrderCount() {
		return orderCount;
	}
	public void setOrderCount(Integer orderCount) {
		this.orderCount = orderCount;
	}
	@Override
	public String toString() {
		return "PaymentDTO [paymentID=" + paymentID + ", transactionCode=" + transactionCode + ", paymentMethod="
				+ paymentMethod + ", paymentAmount=" + paymentAmount + ", refundAmount=" + refundAmount + ", status="
				+ status + ", paymentDate=" + paymentDate + ", orderCount=" + orderCount + "]";
	}
    
    
}
