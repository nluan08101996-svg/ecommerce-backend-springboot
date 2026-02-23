package projectSem4.com.dto;

import java.math.BigDecimal;

public class TopShop {
	 private Integer shopId;
	    private String shopName;
	    private Long totalOrders;
	    private BigDecimal revenue;
	    private BigDecimal avgRating;
	    private String logoUrl;
		
	    public TopShop() {}
	    public TopShop(Integer shopId, String shopName, Long totalOrders, BigDecimal revenue, BigDecimal avgRating,
				String logoUrl) {
			super();
			this.shopId = shopId;
			this.shopName = shopName;
			this.totalOrders = totalOrders;
			this.revenue = revenue;
			this.avgRating = avgRating;
			this.logoUrl = logoUrl;
		}
	    
	    


		public Integer getShopId() {
			return shopId;
		}
		public void setShopId(Integer shopId) {
			this.shopId = shopId;
		}
		public String getShopName() {
			return shopName;
		}
		public void setShopName(String shopName) {
			this.shopName = shopName;
		}
		public Long getTotalOrders() {
			return totalOrders;
		}
		public void setTotalOrders(Long totalOrders) {
			this.totalOrders = totalOrders;
		}
		public BigDecimal getRevenue() {
			return revenue;
		}
		public void setRevenue(BigDecimal revenue) {
			this.revenue = revenue;
		}
		public BigDecimal getAvgRating() {
			return avgRating;
		}
		public void setAvgRating(BigDecimal avgRating) {
			this.avgRating = avgRating;
		}
		public String getLogoUrl() {
			return logoUrl;
		}
		public void setLogoUrl(String logoUrl) {
			this.logoUrl = logoUrl;
		}
		@Override
		public String toString() {
			return "TopShop [shopId=" + shopId + ", shopName=" + shopName + ", totalOrders=" + totalOrders
					+ ", revenue=" + revenue + ", avgRating=" + avgRating + ", logoUrl=" + logoUrl + "]";
		}
	    
	    
}
