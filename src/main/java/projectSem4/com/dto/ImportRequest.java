package projectSem4.com.dto;

import java.math.BigDecimal;

public class ImportRequest {
	 private Long variantId;
	    private Integer quantity;
	    private BigDecimal unitCost;
	    private String note;
	    
	    public ImportRequest() {}
	    public ImportRequest(Long variantId, Integer quantity, BigDecimal unitCost, String note) {
			super();
			this.variantId = variantId;
			this.quantity = quantity;
			this.unitCost = unitCost;
			this.note = note;
		}
		
	    
	    public Long getVariantId() {
			return variantId;
		}


		public void setVariantId(Long variantId) {
			this.variantId = variantId;
		}


		public Integer getQuantity() {
			return quantity;
		}


		public void setQuantity(Integer quantity) {
			this.quantity = quantity;
		}


		public BigDecimal getUnitCost() {
			return unitCost;
		}


		public void setUnitCost(BigDecimal unitCost) {
			this.unitCost = unitCost;
		}


		public String getNote() {
			return note;
		}


		public void setNote(String note) {
			this.note = note;
		}


		


		@Override
		public String toString() {
			return "ImportRequest [variantId=" + variantId + ", quantity=" + quantity + ", unitCost=" + unitCost
					+ ", note=" + note + "]";
		}
	    
	    
}
