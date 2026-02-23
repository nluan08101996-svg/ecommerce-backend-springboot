package projectSem4.com.dto;

import java.time.LocalDateTime;

public class RecentOrderDTO {
	private String orderId;
    private String buyerName;
    private String shopName;
    private Double totalAmount;
    private Integer status;
    private LocalDateTime orderDate;
    
    public RecentOrderDTO() {}
    
	public RecentOrderDTO(String orderId, String buyerName, String shopName, Double totalAmount, Integer status,
			LocalDateTime orderDate) {
		super();
		this.orderId = orderId;
		this.buyerName = buyerName;
		this.shopName = shopName;
		this.totalAmount = totalAmount;
		this.status = status;
		this.orderDate = orderDate;
	}

	public String getOrderId() {
		return orderId;
	}

	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}

	public String getBuyerName() {
		return buyerName;
	}

	public void setBuyerName(String buyerName) {
		this.buyerName = buyerName;
	}

	public String getShopName() {
		return shopName;
	}

	public void setShopName(String shopName) {
		this.shopName = shopName;
	}

	public Double getTotalAmount() {
		return totalAmount;
	}

	public void setTotalAmount(Double totalAmount) {
		this.totalAmount = totalAmount;
	}

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}

	public LocalDateTime getOrderDate() {
		return orderDate;
	}

	public void setOrderDate(LocalDateTime orderDate) {
		this.orderDate = orderDate;
	}

	@Override
	public String toString() {
		return "RecentOrderDTO [orderId=" + orderId + ", buyerName=" + buyerName + ", shopName=" + shopName
				+ ", totalAmount=" + totalAmount + ", status=" + status + ", orderDate=" + orderDate + "]";
	}
    
    
}
