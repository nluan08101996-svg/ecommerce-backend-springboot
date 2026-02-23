package projectSem4.com.model.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CommissionRateHistory {

	private Integer id;
	 private BigDecimal rate;
	 private LocalDateTime effectiveFrom;
	 private LocalDateTime effectiveTo;
	 private String note;
	 private LocalDateTime createdAt;
	 
	 public CommissionRateHistory() {}
	public CommissionRateHistory(Integer id, BigDecimal rate, LocalDateTime effectiveFrom, LocalDateTime effectiveTo,
			String note, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.rate = rate;
		this.effectiveFrom = effectiveFrom;
		this.effectiveTo = effectiveTo;
		this.note = note;
		this.createdAt = createdAt;
	}
	public Integer getId() {
		return id;
	}
	public void setId(Integer id) {
		this.id = id;
	}
	public BigDecimal getRate() {
		return rate;
	}
	public void setRate(BigDecimal rate) {
		this.rate = rate;
	}
	public LocalDateTime getEffectiveFrom() {
		return effectiveFrom;
	}
	public void setEffectiveFrom(LocalDateTime effectiveFrom) {
		this.effectiveFrom = effectiveFrom;
	}
	public LocalDateTime getEffectiveTo() {
		return effectiveTo;
	}
	public void setEffectiveTo(LocalDateTime effectiveTo) {
		this.effectiveTo = effectiveTo;
	}
	public String getNote() {
		return note;
	}
	public void setNote(String note) {
		this.note = note;
	}
	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
	@Override
	public String toString() {
		return "CommissionRateHistory [id=" + id + ", rate=" + rate + ", effectiveFrom=" + effectiveFrom
				+ ", effectiveTo=" + effectiveTo + ", note=" + note + ", createdAt=" + createdAt + "]";
	}
	 
	public boolean isActive() {
	     return effectiveTo == null;
	 }
	 
	 public String getStatusText() {
	     return isActive() ? "Đang áp dụng" : "Đã hết hiệu lực";
	 }
	 
}
