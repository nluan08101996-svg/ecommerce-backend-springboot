package projectSem4.com.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class OrderInfoDTO {
	private String orderId;
	private String buyerName;
	private String buyerPhone;
	private String shopName;
	private BigDecimal totalAmount;
	private Integer orderStatus;
	private LocalDateTime orderDate;
	private BigDecimal orderRefund;
	public OrderInfoDTO() {}
	
	public OrderInfoDTO(String orderId, String buyerName, String buyerPhone, String shopName, BigDecimal totalAmount,
			Integer orderStatus, LocalDateTime orderDate, BigDecimal orderRefund) {
		super();
		this.orderId = orderId;
		this.buyerName = buyerName;
		this.buyerPhone = buyerPhone;
		this.shopName = shopName;
		this.totalAmount = totalAmount;
		this.orderStatus = orderStatus;
		this.orderDate = orderDate;
		this.orderRefund = orderRefund;
	}

	public String getBuyerPhone() {
		return buyerPhone;
	}

	public void setBuyerPhone(String buyerPhone) {
		this.buyerPhone = buyerPhone;
	}

	public Integer getOrderStatus() {
		return orderStatus;
	}

	public void setOrderStatus(Integer orderStatus) {
		this.orderStatus = orderStatus;
	}

	public LocalDateTime getOrderDate() {
		return orderDate;
	}

	public void setOrderDate(LocalDateTime orderDate) {
		this.orderDate = orderDate;
	}

	public BigDecimal getOrderRefund() {
		return orderRefund;
	}

	public void setOrderRefund(BigDecimal orderRefund) {
		this.orderRefund = orderRefund;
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
	public BigDecimal getTotalAmount() {
		return totalAmount;
	}
	public void setTotalAmount(BigDecimal totalAmount) {
		this.totalAmount = totalAmount;
	}

	@Override
	public String toString() {
		return "OrderInfoDTO [orderId=" + orderId + ", buyerName=" + buyerName + ", buyerPhone=" + buyerPhone
				+ ", shopName=" + shopName + ", totalAmount=" + totalAmount + ", orderStatus=" + orderStatus
				+ ", orderDate=" + orderDate + ", orderRefund=" + orderRefund + "]";
	}

	
}
