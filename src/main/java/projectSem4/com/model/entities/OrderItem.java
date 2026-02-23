package projectSem4.com.model.entities;

import java.math.BigDecimal;

public class OrderItem {
	private int orderItemId ;
	private String orderId ;
	private int  productVariantId ;
	private int  quantity ;
	private BigDecimal  unitPrice = BigDecimal.ZERO;
	private int  flashSaleId ;
	private BigDecimal subtotal = BigDecimal.ZERO;
	private BigDecimal discountAllocated = BigDecimal.ZERO;
	private BigDecimal finalPrice = BigDecimal.ZERO;
	private BigDecimal unitFinalPrice = BigDecimal.ZERO;
	private Integer qtyRefunded;
	private BigDecimal amountRefunded = BigDecimal.ZERO;
	private int itemRefundStatus;
	
	public OrderItem() {}

	



	public OrderItem(int orderItemId, String orderId, int productVariantId, int quantity, BigDecimal unitPrice,
			int flashSaleId, BigDecimal subtotal, BigDecimal discountAllocated, BigDecimal finalPrice, BigDecimal unitFinalPrice,
			Integer qtyRefunded, BigDecimal amountRefunded, int itemRefundStatus) {
		super();
		this.orderItemId = orderItemId;
		this.orderId = orderId;
		this.productVariantId = productVariantId;
		this.quantity = quantity;
		this.unitPrice = unitPrice;
		this.flashSaleId = flashSaleId;
		this.subtotal = subtotal;
		this.discountAllocated = discountAllocated;
		this.finalPrice = finalPrice;
		this.unitFinalPrice = unitFinalPrice;
		this.qtyRefunded = qtyRefunded;
		this.amountRefunded = amountRefunded;
		this.itemRefundStatus = itemRefundStatus;
	}





	public Integer getQtyRefunded() {
		return qtyRefunded;
	}





	public void setQtyRefunded(Integer qtyRefunded) {
		this.qtyRefunded = qtyRefunded;
	}





	public BigDecimal getAmountRefunded() {
		return amountRefunded;
	}





	public void setAmountRefunded(BigDecimal amountRefunded) {
		this.amountRefunded = amountRefunded;
	}





	public int getItemRefundStatus() {
		return itemRefundStatus;
	}





	public void setItemRefundStatus(int itemRefundStatus) {
		this.itemRefundStatus = itemRefundStatus;
	}





	public BigDecimal getDiscountAllocated() {
		return discountAllocated;
	}


	public void setDiscountAllocated(BigDecimal discountAllocated) {
		this.discountAllocated = discountAllocated;
	}


	public BigDecimal getFinalPrice() {
		return finalPrice;
	}


	public void setFinalPrice(BigDecimal finalPrice) {
		this.finalPrice = finalPrice;
	}


	public BigDecimal getUnitFinalPrice() {
		return unitFinalPrice;
	}


	public void setUnitFinalPrice(BigDecimal unitFinalPrice) {
		this.unitFinalPrice = unitFinalPrice;
	}


	public int getOrderItemId() {
		return orderItemId;
	}

	public void setOrderItemId(int orderItemId) {
		this.orderItemId = orderItemId;
	}

	public String getOrderId() {
		return orderId;
	}

	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}

	public int getProductVariantId() {
		return productVariantId;
	}

	public void setProductVariantId(int productVariantId) {
		this.productVariantId = productVariantId;
	}


	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public void setUnitPrice(BigDecimal unitPrice) {
		this.unitPrice = unitPrice;
	}

	public int getFlashSaleId() {
		return flashSaleId;
	}

	public void setFlashSaleId(int flashSaleId) {
		this.flashSaleId = flashSaleId;
	}

	public BigDecimal getSubtotal() {
		return subtotal;
	}

	public void setSubtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
	}





	public int getQuantity() {
		return quantity;
	}





	public void setQuantity(int quantity) {
		this.quantity = quantity;
	}





	@Override
	public String toString() {
		return "OrderItem [orderItemId=" + orderItemId + ", orderId=" + orderId + ", productVariantId="
				+ productVariantId + ", quantity=" + quantity + ", unitPrice=" + unitPrice + ", flashSaleId="
				+ flashSaleId + ", subtotal=" + subtotal + ", discountAllocated=" + discountAllocated + ", finalPrice="
				+ finalPrice + ", unitFinalPrice=" + unitFinalPrice + ", qtyRefunded=" + qtyRefunded
				+ ", amountRefunded=" + amountRefunded + ", itemRefundStatus=" + itemRefundStatus + "]";
	}


	

	
	
	
}
