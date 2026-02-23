package projectSem4.com.dto;

import java.math.BigDecimal;

public class RevenueChartData {
	 private String period; // Date, Week, Month
	    private BigDecimal revenue;
	    private BigDecimal commission;
	    private Long orderCount;
	    
	    public RevenueChartData() {}
	    
		public RevenueChartData(String period, BigDecimal revenue, BigDecimal commission, Long orderCount) {
			super();
			this.period = period;
			this.revenue = revenue;
			this.commission = commission;
			this.orderCount = orderCount;
		}

		public String getPeriod() {
			return period;
		}

		public void setPeriod(String period) {
			this.period = period;
		}

		public BigDecimal getRevenue() {
			return revenue;
		}

		public void setRevenue(BigDecimal revenue) {
			this.revenue = revenue;
		}

		public BigDecimal getCommission() {
			return commission;
		}

		public void setCommission(BigDecimal commission) {
			this.commission = commission;
		}

		public Long getOrderCount() {
			return orderCount;
		}

		public void setOrderCount(Long orderCount) {
			this.orderCount = orderCount;
		}

		@Override
		public String toString() {
			return "RevenueChartData [period=" + period + ", revenue=" + revenue + ", commission=" + commission
					+ ", orderCount=" + orderCount + "]";
		}
	    
	    
}
