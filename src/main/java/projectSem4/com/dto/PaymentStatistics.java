package projectSem4.com.dto;

import java.math.BigDecimal;

public class PaymentStatistics {
	private BigDecimal totalIncome = BigDecimal.ZERO;
	private BigDecimal totalRefund = BigDecimal.ZERO;
	private BigDecimal totalPending = BigDecimal.ZERO;
	
	public PaymentStatistics() {}
	public PaymentStatistics(BigDecimal totalIncome, BigDecimal totalRefund, BigDecimal totalPending) {
		super();
		this.totalIncome = totalIncome;
		this.totalRefund = totalRefund;
		this.totalPending = totalPending;
	}
	public BigDecimal getTotalIncome() {
		return totalIncome;
	}
	public void setTotalIncome(BigDecimal totalIncome) {
		this.totalIncome = totalIncome;
	}
	public BigDecimal getTotalRefund() {
		return totalRefund;
	}
	public void setTotalRefund(BigDecimal totalRefund) {
		this.totalRefund = totalRefund;
	}
	public BigDecimal getTotalPending() {
		return totalPending;
	}
	public void setTotalPending(BigDecimal totalPending) {
		this.totalPending = totalPending;
	}
	public BigDecimal getNetAmount() {
        return totalIncome.subtract(totalRefund);
    }
	@Override
	public String toString() {
		return "PaymentStatistics [totalIncome=" + totalIncome + ", totalRefund=" + totalRefund + ", totalPending="
				+ totalPending + "]";
	}
	
	

}
