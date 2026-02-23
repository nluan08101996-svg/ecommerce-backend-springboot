package projectSem4.com.model.enums;

public enum ShipmentStatus {
	NOT_READY(0, "Not Ready", "Not ready - shop is preparing"),
	PENDING(1, "Pending", "Ready - waiting for shipper to pick up"),
	ASSIGNED(2, "Assigned", "Shipper has accepted the order"),
	PICKED(3, "Picked", "Shipper has picked up the goods from the shop and is on the way to deliver to you"),
	DELIVERED(4, "Delivered", "Successfully delivered"),
	FAILED(5, "Failed", "Delivery failed"),
	RETURNED(6, "Returned", "Returned to shop");

    private final int value;
    private final String label;
    private final String description;

    ShipmentStatus(int value, String label, String description) {
        this.value = value;
        this.label = label;
        this.description = description;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Lấy enum từ giá trị int (ví dụ từ DB)
     */
    public static ShipmentStatus fromValue(int value) {
        for (ShipmentStatus status : ShipmentStatus.values()) {
            if (status.value == value) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown ShipmentStatus value: " + value);
    }

    @Override
    public String toString() {
        return label;
    }
}
