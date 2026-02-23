package projectSem4.com.model.modelViews;

import java.math.BigDecimal;

public class ProductCartView {

    private int productID;
    private String productName;
    private String image;

    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private BigDecimal flashSalePrice;

    private Double avgRating;
    private Integer soldCount;

    public ProductCartView() {
    }

    // ====== GETTER & SETTER ======

    public int getProductID() {
        return productID;
    }

    public void setProductID(int productID) {
        this.productID = productID;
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

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public void setMinPrice(BigDecimal minPrice) {
        this.minPrice = minPrice;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public void setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
    }

    public BigDecimal getFlashSalePrice() {
        return flashSalePrice;
    }

    public void setFlashSalePrice(BigDecimal flashSalePrice) {
        this.flashSalePrice = flashSalePrice;
    }

    public Double getAvgRating() {
        return avgRating;
    }

    public void setAvgRating(Double avgRating) {
        this.avgRating = avgRating;
    }

    public Integer getSoldCount() {
        return soldCount;
    }

    public void setSoldCount(Integer soldCount) {
        this.soldCount = soldCount;
    }

    @Override
    public String toString() {
        return "ProductCartView{" +
                "productID=" + productID +
                ", productName='" + productName + '\'' +
                ", image='" + image + '\'' +
                ", minPrice=" + minPrice +
                ", maxPrice=" + maxPrice +
                ", flashSalePrice=" + flashSalePrice +
                ", avgRating=" + avgRating +
                ", soldCount=" + soldCount +
                '}';
    }
}
