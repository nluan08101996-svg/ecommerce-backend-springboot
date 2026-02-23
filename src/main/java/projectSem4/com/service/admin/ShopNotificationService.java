package projectSem4.com.service.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import projectSem4.com.model.entities.ShopNotification;
import projectSem4.com.model.repositories.ShopNotificationRepository;

import java.time.LocalDateTime;
import java.util.Map;

@Service
public class ShopNotificationService {

	@Autowired
	private ShopNotificationRepository repo;

	/* ===================== CREATE ===================== */

	/**
	 * Creates a new order notification for the shop.
	 *
	 * @param shopId    The ID of the shop.
	 * @param buyerName The name of the buyer.
	 * @param orderCode The order code.
	 * @param orderId   The order ID.
	 * @return String Success or failure message.
	 */
	public String createNewOrderNotification(int shopId, String buyerName, String orderCode, String orderId) {
		try {
			// Prepare the notification title, message, and redirect URL
			String title = "New Order Alert - A New Order has been placed!";
			String message = buyerName + " has placed a new order. Please review the order details.";
			String redirectUrl = "/seller/order/" + orderId; // Link to the order page for the shop

			// Create a new ShopNotification object
			ShopNotification notification = new ShopNotification();
			notification.setShopId(shopId);
			notification.setTitle(title);
			notification.setMessage(message);
			notification.setType(2); // Set type to 2 for new orders (you can customize this type as needed)
			notification.setRedirectUrl(redirectUrl);
			notification.setIsRead(0); // Default value for unread notifications
			notification.setCreatedAt(LocalDateTime.now()); // Set the current time as the creation time

			// Insert the notification into the database and return the response
			Integer notificationId = repo.createReturningId(notification); // Call the method to insert the notification
																			// and return the ID

			// Check if the insertion was successful and return the appropriate message
			if (notificationId != null) {
				return "New order notification created successfully!";
			} else {
				return "Failed to create new order notification.";
			}
		} catch (Exception e) {
			System.err.println("Error creating new order notification: " + e.getMessage());
			return "An error occurred while creating the new order notification.";
		}
	}

	// Other methods can be added here, such as methods for refund notifications,
	// etc.
	public String createRefundRequestNotification(int shopId, String buyerFullName, String orderCode, String reason) {
	    try {
	        // Prepare the notification title, message, and redirect URL
	        String title = "Refund Request - Buyer Has Requested a Refund for Order " + orderCode;
	        String message = buyerFullName + " has requested a refund for order " + orderCode + ".\nReason: " + reason + ".\nYou can review the refund request and process it here.";
	        String redirectUrl = "/seller/refund"; // Link to the seller's refund page where they can review and process the refund request

	        // Create a new ShopNotification object
	        ShopNotification notification = new ShopNotification();
	        notification.setShopId(shopId);
	        notification.setTitle(title);
	        notification.setMessage(message);
	        notification.setType(2);  // Set type to 2 for refund requests (you can customize this type as needed)
	        notification.setRedirectUrl(redirectUrl);
	        notification.setIsRead(0); // Default value for unread notifications
	        notification.setCreatedAt(LocalDateTime.now()); // Set the current time as the creation time

	        // Insert the notification into the database and return the response
	        Integer notificationId = repo.createReturningId(notification); // Call the method to insert the notification and return the ID

	        // Check if the insertion was successful and return the appropriate message
	        if (notificationId != null) {
	            return "Refund request notification created successfully!";
	        } else {
	            return "Failed to create refund request notification.";
	        }
	    } catch (Exception e) {
	        System.err.println("Error creating refund request notification: " + e.getMessage());
	        return "An error occurred while creating the refund request notification.";
	    }
	}
	
	public String createRefundRequestRejectionDisputeNotification(int adminId, String buyerName, String orderCode) {
        try {
            // Prepare the notification title, message, and redirect URL
            String title = "Refund Request Rejection Dispute – Buyer Reports Disagreement";
            String message = "Buyer " + buyerName + " has reported disagreement with the shop's rejection of the refund request for order " + orderCode + ". Please review the issue.";
            String redirectUrl = "/admin/refunds"; // Link to the admin's refunds page to review the dispute

            // Create a new ShopNotification object for the admin
            ShopNotification notification = new ShopNotification();
            notification.setShopId(adminId); // Set admin's ID (can be used for targeting admins)
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setType(2);  // Set type to 2 for refund requests (you can customize this type as needed)
            notification.setRedirectUrl(redirectUrl);
            notification.setIsRead(0); // Default value for unread notifications
            notification.setCreatedAt(LocalDateTime.now()); // Set the current time as the creation time

            // Insert the notification into the database and return the response
            Integer notificationId = repo.createReturningId(notification); // Call the method to insert the notification and return the ID

            // Check if the insertion was successful and return the appropriate message
            if (notificationId != null) {
                return "Refund request rejection dispute notification created for Admin successfully!";
            } else {
                return "Failed to create refund request rejection dispute notification for Admin.";
            }
        } catch (Exception e) {
            System.err.println("Error creating refund request rejection dispute notification: " + e.getMessage());
            return "An error occurred while creating the refund request rejection dispute notification for Admin.";
        }
    }
	

}
