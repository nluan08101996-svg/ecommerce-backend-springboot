package projectSem4.com.dto;

import java.math.BigDecimal;

public class TopProduct {
	private Integer productId;
    private String productName;
    private String shopName;
    private Integer soldQuantity;
    private BigDecimal revenue;
    private String imageUrl;
	
    public TopProduct() {}
    public TopProduct(Integer productId, String productName, String shopName, Integer soldQuantity, BigDecimal revenue,
			String imageUrl) {
		super();
		this.productId = productId;
		this.productName = productName;
		this.shopName = shopName;
		this.soldQuantity = soldQuantity;
		this.revenue = revenue;
		this.imageUrl = imageUrl;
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
	public BigDecimal getRevenue() {
		return revenue;
	}
	public void setRevenue(BigDecimal revenue) {
		this.revenue = revenue;
	}
	public String getImageUrl() {
		return imageUrl;
	}
	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}
	@Override
	public String toString() {
		return "TopProduct [productId=" + productId + ", productName=" + productName + ", shopName=" + shopName
				+ ", soldQuantity=" + soldQuantity + ", revenue=" + revenue + ", imageUrl=" + imageUrl + "]";
	}
    
    
}
