package projectSem4.com.dto;

import java.math.BigDecimal;

public class TopCategory {
	private Integer categoryId;
    private String categoryName;
    private Long totalProducts;
    private Long totalOrders;
    private BigDecimal revenue;
	
    public TopCategory() {}
    public TopCategory(Integer categoryId, String categoryName, Long totalProducts, Long totalOrders,
			BigDecimal revenue) {
		super();
		this.categoryId = categoryId;
		this.categoryName = categoryName;
		this.totalProducts = totalProducts;
		this.totalOrders = totalOrders;
		this.revenue = revenue;
	}
    
    


	public Integer getCategoryId() {
		return categoryId;
	}
	public void setCategoryId(Integer categoryId) {
		this.categoryId = categoryId;
	}
	public String getCategoryName() {
		return categoryName;
	}
	public void setCategoryName(String categoryName) {
		this.categoryName = categoryName;
	}
	public Long getTotalProducts() {
		return totalProducts;
	}
	public void setTotalProducts(Long totalProducts) {
		this.totalProducts = totalProducts;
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
	@Override
	public String toString() {
		return "TopCategory [categoryId=" + categoryId + ", categoryName=" + categoryName + ", totalProducts="
				+ totalProducts + ", totalOrders=" + totalOrders + ", revenue=" + revenue + "]";
	}
    
    
}
