package projectSem4.com.dto;

import java.math.BigDecimal;
import java.util.List;

public class PaymentDetailDTO {
	private Integer paymentId;
	private String transactionCode;
	private String paymentMethod;
	private BigDecimal paymentAmount;
	private BigDecimal refundAmount;
	private String paymentDate;
	private Integer status;
	private String gatewayTransactionNo;
	private List<OrderInfoDTO> orders;
	private List<RefundHistoryDTO> refundHistory;

	public BigDecimal getNetAmount() {
		if (refundAmount == null)
			return paymentAmount;
		return paymentAmount.subtract(refundAmount);
	}

	public PaymentDetailDTO() {
	}

	public PaymentDetailDTO(Integer paymentId, String transactionCode, String paymentMethod, BigDecimal paymentAmount,
			BigDecimal refundAmount, String paymentDate, Integer status, String gatewayTransactionNo,
			List<OrderInfoDTO> orders, List<RefundHistoryDTO> refundHistory) {
		super();
		this.paymentId = paymentId;
		this.transactionCode = transactionCode;
		this.paymentMethod = paymentMethod;
		this.paymentAmount = paymentAmount;
		this.refundAmount = refundAmount;
		this.paymentDate = paymentDate;
		this.status = status;
		this.gatewayTransactionNo = gatewayTransactionNo;
		this.orders = orders;
		this.refundHistory = refundHistory;
	}

	public Integer getPaymentId() {
		return paymentId;
	}

	public void setPaymentId(Integer paymentId) {
		this.paymentId = paymentId;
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

	public String getPaymentDate() {
		return paymentDate;
	}

	public void setPaymentDate(String paymentDate) {
		this.paymentDate = paymentDate;
	}

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}

	public String getGatewayTransactionNo() {
		return gatewayTransactionNo;
	}

	public void setGatewayTransactionNo(String gatewayTransactionNo) {
		this.gatewayTransactionNo = gatewayTransactionNo;
	}

	public List<OrderInfoDTO> getOrders() {
		return orders;
	}

	public void setOrders(List<OrderInfoDTO> orders) {
		this.orders = orders;
	}

	public List<RefundHistoryDTO> getRefundHistory() {
		return refundHistory;
	}

	public void setRefundHistory(List<RefundHistoryDTO> refundHistory) {
		this.refundHistory = refundHistory;
	}

	@Override
	public String toString() {
		return "PaymentDetailDTO [paymentId=" + paymentId + ", transactionCode=" + transactionCode + ", paymentMethod="
				+ paymentMethod + ", paymentAmount=" + paymentAmount + ", refundAmount=" + refundAmount
				+ ", paymentDate=" + paymentDate + ", status=" + status + ", gatewayTransactionNo="
				+ gatewayTransactionNo + ", orders=" + orders + ", refundHistory=" + refundHistory + "]";
	}

}
