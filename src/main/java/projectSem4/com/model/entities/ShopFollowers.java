package projectSem4.com.model.entities;

import java.time.LocalDateTime;

public class ShopFollowers {

	private int followId;
	private int shopId;
	private int userId;
	private Integer status; // 1 = following, 0 = unfollow (soft delete)
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public ShopFollowers() {
	}

	public ShopFollowers(int followId, int shopId, int userId, Integer status, LocalDateTime createdAt,
			LocalDateTime updatedAt) {
		super();
		this.followId = followId;
		this.shopId = shopId;
		this.userId = userId;
		this.status = status;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

	public int getFollowId() {
		return followId;
	}

	public void setFollowId(int followId) {
		this.followId = followId;
	}

	public int getShopId() {
		return shopId;
	}

	public void setShopId(int shopId) {
		this.shopId = shopId;
	}

	public int getUserId() {
		return userId;
	}

	public void setUserId(int userId) {
		this.userId = userId;
	}

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Override
	public String toString() {
		return "ShopFollowers [followId=" + followId + ", shopId=" + shopId + ", userId=" + userId + ", status="
				+ status + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + "]";
	}
}
