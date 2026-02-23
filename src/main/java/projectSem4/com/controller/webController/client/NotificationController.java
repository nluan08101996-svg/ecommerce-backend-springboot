package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import projectSem4.com.model.entities.BuyerNotification;
import projectSem4.com.service.admin.BuyerNotificationService;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/client/notifications")
public class NotificationController {

	@Autowired
	private BuyerNotificationService notificationService;

	/** Trang danh sách thông báo (giống Shopee) */
	@GetMapping
	public String index(Model model, HttpSession session,
			@RequestParam(value = "tab", required = false, defaultValue = "all") String tab,
			@RequestParam(value = "type", required = false) Integer type, // ✅ thêm
			@RequestParam(value = "page", required = false, defaultValue = "0") int page,
			@RequestParam(value = "size", required = false, defaultValue = "20") int size) {

		Integer buyerId = (Integer) session.getAttribute("userId");
		if (buyerId == null)
			return "redirect:/login?redirect=/client/notifications";

		List<BuyerNotification> list;
		int totalPages;

		// ✅ validate type (tuỳ bạn quy ước, ví dụ type >= 0)
		if (type != null && type < 0)
			type = null;

		switch (tab) {
		case "unread" -> {
			if (type == null) {
				list = notificationService.findUnreadByBuyerId(buyerId, page, size);
				totalPages = notificationService.countUnreadPages(buyerId, size);
			} else {
				list = notificationService.findUnreadByBuyerIdAndType(buyerId, type, page, size);
				totalPages = notificationService.countUnreadPagesByType(buyerId, type, size);
			}
		}
		default -> {
			if (type == null) {
				list = notificationService.findByBuyerId(buyerId, page, size);
				totalPages = notificationService.countPages(buyerId, size);
			} else {
				list = notificationService.findByBuyerIdAndType(buyerId, type, page, size);
				totalPages = notificationService.countPagesByType(buyerId, type, size);
			}
		}
		}

		if (list == null)
			list = Collections.emptyList();

		model.addAttribute("tab", tab);
		model.addAttribute("type", type); // ✅ để view giữ filter khi chuyển trang
		model.addAttribute("notifications", list);
		model.addAttribute("currentPage", page);
		model.addAttribute("size", size);
		model.addAttribute("totalPages", totalPages);

		// badge counts (toàn bộ)
		model.addAttribute("unreadCount", notificationService.countUnread(buyerId));

		// (tuỳ chọn) unread count theo type để show badge theo filter
		model.addAttribute("unreadCountByType",
				type == null ? null : notificationService.countUnreadByType(buyerId, type));

		return "client/notification/notificationIndex";
	}

	/** Khi user click vào 1 thông báo trong dropdown */
	@GetMapping("/open/{id}")
	public String openNotification(@PathVariable("id") Integer id) {
		BuyerNotification notif = notificationService.findById(id);

		if (notif != null) {
			// ✅ Cập nhật trạng thái (đã đọc + đã click)
			notificationService.markReadAndClicked(id);

			// ✅ Redirect sang URL gốc
			String redirect = notif.getRedirectUrl();
			if (redirect != null && !redirect.isBlank()) {
				if (redirect.startsWith("/"))
					return "redirect:" + redirect;
				if (redirect.startsWith("http"))
					return "redirect:" + redirect;
			}
		}
		return "redirect:/";
	}

	/** Mark read 1 thông báo (Ajax) */
	@PostMapping("/read/{id}")
	@ResponseBody
	public Map<String, Object> markRead(@PathVariable("id") Integer id) {
		try {
			boolean ok = notificationService.markRead(id);
			return Map.of("ok", ok);
		} catch (Exception e) {
			return Map.of("ok", false, "message", e.getMessage());
		}
	}

	/** Mark read all (Ajax) */
	@PostMapping("/read-all")
	@ResponseBody
	public Map<String, Object> markAllRead(HttpSession session) {
		try {
			Integer buyerId = (Integer) session.getAttribute("userId");
			if (buyerId == null)
				return Map.of("ok", false, "message", "Not logged in");
			int rows = notificationService.markAllReadByBuyerId(buyerId);
			return Map.of("ok", true, "rows", rows);
		} catch (Exception e) {
			return Map.of("ok", false, "message", e.getMessage());
		}
	}
}
