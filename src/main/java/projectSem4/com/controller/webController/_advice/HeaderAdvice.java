// HeaderAdvice.java
package projectSem4.com.controller.webController._advice;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import projectSem4.com.model.entities.BuyerNotification;
import projectSem4.com.service.admin.BuyerNotificationService;
import projectSem4.com.service.client.SearchKeyService;

import java.util.List;

@ControllerAdvice(basePackages = "projectSem4.com.controller.webController")
public class HeaderAdvice {

	@Autowired
	private BuyerNotificationService buyerNotificationService;

	@Autowired
	private SearchKeyService searchKeyService;

	@ModelAttribute
	public void injectHeaderData(Model model, HttpServletRequest request) {

		// ===================== SEARCH HISTORY (TOP 5) =====================
		try {
			List<String> top5 = searchKeyService.getTop5RecentKeywords();
			model.addAttribute("searchHistory", top5);
		} catch (Exception e) {
			model.addAttribute("searchHistory", List.of());
		}

		// ===================== NOTIFICATIONS (GIỐNG HOME CONTROLLER)
		// =====================
		Integer userId = getCurrentUserId(request);

		// guest
		if (userId == null) {
			model.addAttribute("myNotifications", List.of());
			model.addAttribute("myUnreadCount", 0);
			return;
		}

		try {
			// 1) List: lấy danh sách thông báo của user (mới nhất), chỉ lấy 10 cái để
			// render dropdown
			List<BuyerNotification> allOfUser = buyerNotificationService.findByUser(userId);
			List<BuyerNotification> latest10 = (allOfUser == null) ? List.of() : allOfUser.stream().limit(10).toList();

			// 2) Badge: unread count
			int unread = buyerNotificationService.countUnreadByUser(userId);

			model.addAttribute("myNotifications", latest10);
			model.addAttribute("myUnreadCount", unread);

		} catch (Exception e) {
			model.addAttribute("myNotifications", List.of());
			model.addAttribute("myUnreadCount", 0);
		}
	}

	private Integer getCurrentUserId(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null)
			return null;

		Object uid = session.getAttribute("userId");
		return (uid instanceof Integer) ? (Integer) uid : null;
	}
}
