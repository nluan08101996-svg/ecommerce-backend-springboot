package projectSem4.com.dto;

import java.math.BigDecimal;

public class ProductSalesDTO {
	 private Integer productId;
	    private String productName;
	    private String imageUrl;
	    private int quantitySold;
	    private BigDecimal revenue;
	    
	    // Constructors
	    public ProductSalesDTO() {}
	    
	    public ProductSalesDTO(Integer productId, String productName, String imageUrl, 
	                          int quantitySold, BigDecimal revenue) {
	        this.productId = productId;
	        this.productName = productName;
	        this.imageUrl = imageUrl;
	        this.quantitySold = quantitySold;
	        this.revenue = revenue;
	    }
	    
	    // Getters and Setters
	    public Integer getProductId() { return productId; }
	    public void setProductId(Integer productId) { this.productId = productId; }
	    
	    public String getProductName() { return productName; }
	    public void setProductName(String productName) { this.productName = productName; }
	    
	    public String getImageUrl() { return imageUrl; }
	    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
	    
	    public int getQuantitySold() { return quantitySold; }
	    public void setQuantitySold(int quantitySold) { this.quantitySold = quantitySold; }
	    
	    public BigDecimal getRevenue() { return revenue; }
	    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
}
