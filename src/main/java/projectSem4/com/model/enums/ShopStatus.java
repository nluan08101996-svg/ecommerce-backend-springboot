package projectSem4.com.model.enums;

public enum ShopStatus {
	PENDING(0, "Pending Approval"),   // Chờ duyệt
    ACTIVE(1, "Active"),              // Đang hoạt động
    BLOCKED(2, "Blocked"),            // Bị khóa (vi phạm)
    INACTIVE(3, "Inactive"),          // Tạm ngưng bán
    CLOSED(4, "Closed");              // Đã đóng vĩnh viễn

    private final int code;
    private final String description;

    ShopStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static ShopStatus fromCode(int code) {
        for (ShopStatus status : ShopStatus.values()) {
            if (status.code == code) return status;
        }
        return null;
    }
}
