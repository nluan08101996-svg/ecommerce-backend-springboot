package projectSem4.com.dto;

public class ProductViewHome {
	 private Integer productId;
     private String productName;
     private String image;
     private Integer shopID;
     private Integer categoryID;
     private Double originalPrice;
     private Double displayPrice;
     private Boolean isFlashSale;
     private Integer maxDiscountPercent;
     
     public ProductViewHome() {}
	public ProductViewHome(Integer productId, String productName, String image, Integer shopID, Integer categoryID,
			Double originalPrice, Double displayPrice, Boolean isFlashSale, Integer maxDiscountPercent) {
		super();
		this.productId = productId;
		this.productName = productName;
		this.image = image;
		this.shopID = shopID;
		this.categoryID = categoryID;
		this.originalPrice = originalPrice;
		this.displayPrice = displayPrice;
		this.isFlashSale = isFlashSale;
		this.maxDiscountPercent = maxDiscountPercent;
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
	public String getImage() {
		return image;
	}
	public void setImage(String image) {
		this.image = image;
	}
	public Integer getShopID() {
		return shopID;
	}
	public void setShopID(Integer shopID) {
		this.shopID = shopID;
	}
	public Integer getCategoryID() {
		return categoryID;
	}
	public void setCategoryID(Integer categoryID) {
		this.categoryID = categoryID;
	}
	public Double getOriginalPrice() {
		return originalPrice;
	}
	public void setOriginalPrice(Double originalPrice) {
		this.originalPrice = originalPrice;
	}
	public Double getDisplayPrice() {
		return displayPrice;
	}
	public void setDisplayPrice(Double displayPrice) {
		this.displayPrice = displayPrice;
	}
	public Boolean getIsFlashSale() {
		return isFlashSale;
	}
	public void setIsFlashSale(Boolean isFlashSale) {
		this.isFlashSale = isFlashSale;
	}
	public Integer getMaxDiscountPercent() {
		return maxDiscountPercent;
	}
	public void setMaxDiscountPercent(Integer maxDiscountPercent) {
		this.maxDiscountPercent = maxDiscountPercent;
	}
	@Override
	public String toString() {
		return "ProductViewHome [productId=" + productId + ", productName=" + productName + ", image=" + image
				+ ", shopID=" + shopID + ", categoryID=" + categoryID + ", originalPrice=" + originalPrice
				+ ", displayPrice=" + displayPrice + ", isFlashSale=" + isFlashSale + ", maxDiscountPercent="
				+ maxDiscountPercent + "]";
	}
     
     
}
