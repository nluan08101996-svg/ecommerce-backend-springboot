package projectSem4.com.model.modelViews;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class WalletView {
	private Integer walletId; 
	private String ownerType;
	private Integer ownerId;
	private String ownerName;
	private BigDecimal balance = BigDecimal.ZERO;
	private String currency;
	private LocalDateTime lastUpdated;
	private Integer status;
	
	public WalletView() {}
	public WalletView(Integer walletId, String ownerType, Integer ownerId, String ownerName, BigDecimal balance,
			String currency, LocalDateTime lastUpdated, Integer status) {
		super();
		this.walletId = walletId;
		this.ownerType = ownerType;
		this.ownerId = ownerId;
		this.ownerName = ownerName;
		this.balance = balance;
		this.currency = currency;
		this.lastUpdated = lastUpdated;
		this.status = status;
	}

	

	public Integer getWalletId() {
		return walletId;
	}
	public void setWalletId(Integer walletId) {
		this.walletId = walletId;
	}
	public String getOwnerType() {
		return ownerType;
	}
	public void setOwnerType(String ownerType) {
		this.ownerType = ownerType;
	}
	public Integer getOwnerId() {
		return ownerId;
	}
	public void setOwnerId(Integer ownerId) {
		this.ownerId = ownerId;
	}
	public String getOwnerName() {
		return ownerName;
	}
	public void setOwnerName(String ownerName) {
		this.ownerName = ownerName;
	}
	public BigDecimal getBalance() {
		return balance;
	}
	public void setBalance(BigDecimal balance) {
		this.balance = balance;
	}
	public String getCurrency() {
		return currency;
	}
	public void setCurrency(String currency) {
		this.currency = currency;
	}
	public LocalDateTime getLastUpdated() {
		return lastUpdated;
	}
	public void setLastUpdated(LocalDateTime lastUpdated) {
		this.lastUpdated = lastUpdated;
	}
	public Integer getStatus() {
		return status;
	}
	public void setStatus(Integer status) {
		this.status = status;
	}
	@Override
	public String toString() {
		return "WalletView [walletId=" + walletId + ", ownerType=" + ownerType + ", ownerId=" + ownerId + ", ownerName="
				+ ownerName + ", balance=" + balance + ", currency=" + currency + ", lastUpdated=" + lastUpdated
				+ ", status=" + status + "]";
	} 
	
	
	
}
