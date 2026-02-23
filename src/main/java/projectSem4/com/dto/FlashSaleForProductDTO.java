package projectSem4.com.dto;

import java.time.LocalDateTime;

public class FlashSaleForProductDTO {

    private Integer flashSaleItemId;
    private Integer flashSaleId;
    private Integer productId;

    private Integer quantity;
    private Integer percern;       // % giảm
    private Float totalAmount;     // doanh thu cộng dồn
    private Integer status;        // 1 = active, 2 = canceled (null coi như active tuỳ logic)

    private String flashSaleName;  // optional: để hiển thị

    private LocalDateTime startDate;
    private LocalDateTime endDate;

    // hiển thị giá
    private Double basePrice;      // giá gốc (từ biến thể/giá product)
    private Double salePrice;      // = basePrice * (100 - percern)/100

    public FlashSaleForProductDTO() {}

    // tiện debug/log
    @Override
    public String toString() {
        return "FlashSaleForProductDTO{" +
                "flashSaleItemId=" + flashSaleItemId +
                ", flashSaleId=" + flashSaleId +
                ", productId=" + productId +
                ", quantity=" + quantity +
                ", percern=" + percern +
                ", totalAmount=" + totalAmount +
                ", status=" + status +
                ", flashSaleName='" + flashSaleName + '\'' +
                ", startDate=" + startDate +
                ", endDate=" + endDate +
                ", basePrice=" + basePrice +
                ", salePrice=" + salePrice +
                '}';
    }

    // ===== getters/setters =====

    public Integer getFlashSaleItemId() {
        return flashSaleItemId;
    }

    public void setFlashSaleItemId(Integer flashSaleItemId) {
        this.flashSaleItemId = flashSaleItemId;
    }

    public Integer getFlashSaleId() {
        return flashSaleId;
    }

    public void setFlashSaleId(Integer flashSaleId) {
        this.flashSaleId = flashSaleId;
    }

    public Integer getProductId() {
        return productId;
    }

    public void setProductId(Integer productId) {
        this.productId = productId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Integer getPercern() {
        return percern;
    }

    public void setPercern(Integer percern) {
        this.percern = percern;
    }

    public Float getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(Float totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getFlashSaleName() {
        return flashSaleName;
    }

    public void setFlashSaleName(String flashSaleName) {
        this.flashSaleName = flashSaleName;
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDateTime startDate) {
        this.startDate = startDate;
    }

    public LocalDateTime getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDateTime endDate) {
        this.endDate = endDate;
    }

    public Double getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(Double basePrice) {
        this.basePrice = basePrice;
    }

    public Double getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(Double salePrice) {
        this.salePrice = salePrice;
    }
}
