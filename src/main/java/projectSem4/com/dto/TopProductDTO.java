package projectSem4.com.dto;

public class TopProductDTO {
	private Integer productId;
    private String productName;
    private String shopName;
    private Integer soldQuantity;
    private Double revenue;
    
    public TopProductDTO() {}
	public TopProductDTO(Integer productId, String productName, String shopName, Integer soldQuantity, Double revenue) {
		super();
		this.productId = productId;
		this.productName = productName;
		this.shopName = shopName;
		this.soldQuantity = soldQuantity;
		this.revenue = revenue;
	}
	public Integer getProductId() {
		return productId;
	}
	public void setProductId(Integer productId) {
		this.productId = productId;
	}
	public String getProductName() {
		return productName;
	}
	public void setProductName(String productName) {
		this.productName = productName;
	}
	public String getShopName() {
		return shopName;
	}
	public void setShopName(String shopName) {
		this.shopName = shopName;
	}
	public Integer getSoldQuantity() {
		return soldQuantity;
	}
	public void setSoldQuantity(Integer soldQuantity) {
		this.soldQuantity = soldQuantity;
	}
	public Double getRevenue() {
		return revenue;
	}
	public void setRevenue(Double revenue) {
		this.revenue = revenue;
	}
	@Override
	public String toString() {
		return "TopProductDTO [productId=" + productId + ", productName=" + productName + ", shopName=" + shopName
				+ ", soldQuantity=" + soldQuantity + ", revenue=" + revenue + "]";
	}
    
}
