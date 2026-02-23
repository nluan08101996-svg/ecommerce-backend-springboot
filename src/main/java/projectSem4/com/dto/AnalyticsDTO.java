package projectSem4.com.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;


public class AnalyticsDTO {
    // Overview Stats
    private BigDecimal totalRevenue;
    private BigDecimal platformCommission;
    private Long totalOrders;
    private Long completedOrders;
    private Long cancelledOrders;
    private Long totalUsers;
    private Long newUsers;
    private Long totalShops;
    private Long activeShops;
    
    // Revenue by Period
    private List<RevenueChartData> revenueChartData;
    
    // Top Performing
    private List<TopProduct> topProducts;
    private List<TopShop> topShops;
    private List<TopCategory> topCategories;
    
    // Search Analytics
    private List<SearchKeyword> topSearchKeywords;
    
    // User Analytics
    private List<UserGrowthData> userGrowthData;
    
    // Order Analytics
    private OrderStatusBreakdown orderStatusBreakdown;
    
    public AnalyticsDTO() {}

	public AnalyticsDTO(BigDecimal totalRevenue, BigDecimal platformCommission, Long totalOrders, Long completedOrders,
			Long cancelledOrders, Long totalUsers, Long newUsers, Long totalShops, Long activeShops,
			List<RevenueChartData> revenueChartData, List<TopProduct> topProducts, List<TopShop> topShops,
			List<TopCategory> topCategories, List<SearchKeyword> topSearchKeywords, List<UserGrowthData> userGrowthData,
			OrderStatusBreakdown orderStatusBreakdown) {
		super();
		this.totalRevenue = totalRevenue;
		this.platformCommission = platformCommission;
		this.totalOrders = totalOrders;
		this.completedOrders = completedOrders;
		this.cancelledOrders = cancelledOrders;
		this.totalUsers = totalUsers;
		this.newUsers = newUsers;
		this.totalShops = totalShops;
		this.activeShops = activeShops;
		this.revenueChartData = revenueChartData;
		this.topProducts = topProducts;
		this.topShops = topShops;
		this.topCategories = topCategories;
		this.topSearchKeywords = topSearchKeywords;
		this.userGrowthData = userGrowthData;
		this.orderStatusBreakdown = orderStatusBreakdown;
	}



	public BigDecimal getTotalRevenue() {
		return totalRevenue;
	}

	public void setTotalRevenue(BigDecimal totalRevenue) {
		this.totalRevenue = totalRevenue;
	}

	public BigDecimal getPlatformCommission() {
		return platformCommission;
	}

	public void setPlatformCommission(BigDecimal platformCommission) {
		this.platformCommission = platformCommission;
	}

	public Long getTotalOrders() {
		return totalOrders;
	}

	public void setTotalOrders(Long totalOrders) {
		this.totalOrders = totalOrders;
	}

	public Long getCompletedOrders() {
		return completedOrders;
	}

	public void setCompletedOrders(Long completedOrders) {
		this.completedOrders = completedOrders;
	}

	public Long getCancelledOrders() {
		return cancelledOrders;
	}

	public void setCancelledOrders(Long cancelledOrders) {
		this.cancelledOrders = cancelledOrders;
	}

	public Long getTotalUsers() {
		return totalUsers;
	}

	public void setTotalUsers(Long totalUsers) {
		this.totalUsers = totalUsers;
	}

	public Long getNewUsers() {
		return newUsers;
	}

	public void setNewUsers(Long newUsers) {
		this.newUsers = newUsers;
	}

	public Long getTotalShops() {
		return totalShops;
	}

	public void setTotalShops(Long totalShops) {
		this.totalShops = totalShops;
	}

	public Long getActiveShops() {
		return activeShops;
	}

	public void setActiveShops(Long activeShops) {
		this.activeShops = activeShops;
	}

	public List<RevenueChartData> getRevenueChartData() {
		return revenueChartData;
	}

	public void setRevenueChartData(List<RevenueChartData> revenueChartData) {
		this.revenueChartData = revenueChartData;
	}

	public List<TopProduct> getTopProducts() {
		return topProducts;
	}

	public void setTopProducts(List<TopProduct> topProducts) {
		this.topProducts = topProducts;
	}

	public List<TopShop> getTopShops() {
		return topShops;
	}

	public void setTopShops(List<TopShop> topShops) {
		this.topShops = topShops;
	}

	public List<TopCategory> getTopCategories() {
		return topCategories;
	}

	public void setTopCategories(List<TopCategory> topCategories) {
		this.topCategories = topCategories;
	}

	public List<SearchKeyword> getTopSearchKeywords() {
		return topSearchKeywords;
	}

	public void setTopSearchKeywords(List<SearchKeyword> topSearchKeywords) {
		this.topSearchKeywords = topSearchKeywords;
	}

	public List<UserGrowthData> getUserGrowthData() {
		return userGrowthData;
	}

	public void setUserGrowthData(List<UserGrowthData> userGrowthData) {
		this.userGrowthData = userGrowthData;
	}

	public OrderStatusBreakdown getOrderStatusBreakdown() {
		return orderStatusBreakdown;
	}

	public void setOrderStatusBreakdown(OrderStatusBreakdown orderStatusBreakdown) {
		this.orderStatusBreakdown = orderStatusBreakdown;
	}

	@Override
	public String toString() {
		return "AnalyticsDTO [totalRevenue=" + totalRevenue + ", platformCommission=" + platformCommission
				+ ", totalOrders=" + totalOrders + ", completedOrders=" + completedOrders + ", cancelledOrders="
				+ cancelledOrders + ", totalUsers=" + totalUsers + ", newUsers=" + newUsers + ", totalShops="
				+ totalShops + ", activeShops=" + activeShops + ", revenueChartData=" + revenueChartData
				+ ", topProducts=" + topProducts + ", topShops=" + topShops + ", topCategories=" + topCategories
				+ ", topSearchKeywords=" + topSearchKeywords + ", userGrowthData=" + userGrowthData
				+ ", orderStatusBreakdown=" + orderStatusBreakdown + "]";
	}
    
    
}




