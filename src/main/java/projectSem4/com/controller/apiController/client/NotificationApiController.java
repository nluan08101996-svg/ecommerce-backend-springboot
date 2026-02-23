package projectSem4.com.controller.apiController.client;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import projectSem4.com.model.entities.BuyerNotification;
import projectSem4.com.service.admin.BuyerNotificationService;

@RestController
@RequestMapping("/api/client/notifications")
public class NotificationApiController {

    @Autowired
    private BuyerNotificationService notificationService;

    /**
     * API lấy danh sách thông báo
     * tab = all | unread
     * type = optional
     */
    @GetMapping({"","/"})
    public ResponseEntity<?> getNotifications(
            HttpServletRequest req,
            @RequestParam(value = "tab", defaultValue = "all") String tab,
            @RequestParam(value = "type", required = false) Integer type,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {

        Integer buyerId = (Integer) req.getAttribute("userId");
        if (buyerId == null) {
            return ResponseEntity.status(401)
                    .body(Map.of("ok", false, "message", "Not logged in"));
        }

        if (type != null && type < 0) type = null;

        List<BuyerNotification> list;
        int totalPages;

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

        if (list == null) list = Collections.emptyList();

        Map<String, Object> response = new HashMap<>();
        response.put("ok", true);
        response.put("tab", tab);
        response.put("type", type);
        response.put("page", page);
        response.put("size", size);
        response.put("totalPages", totalPages);
        response.put("notifications", list);

        response.put("unreadCount",
                notificationService.countUnread(buyerId));

        response.put("unreadCountByType",
                type == null ? null : notificationService.countUnreadByType(buyerId, type));

        return ResponseEntity.ok(response);
    }

    /**
     * API mở thông báo (mark read + clicked)
     * Frontend tự redirect theo redirectUrl
     */
    @PostMapping("/open/{id}")
    public ResponseEntity<?> openNotification(@PathVariable(name="id") Integer id) {

        BuyerNotification notif = notificationService.findById(id);
        if (notif == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("ok", false, "message", "Notification not found"));
        }

        notificationService.markReadAndClicked(id);

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "redirectUrl", notif.getRedirectUrl()
        ));
    }

    /**
     * Mark read 1 thông báo
     */
    @PostMapping("/read/{id}")
    public ResponseEntity<?> markRead(@PathVariable(name ="id") Integer id) {
        try {
            boolean ok = notificationService.markRead(id);
            return ResponseEntity.ok(Map.of("ok", ok));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("ok", false, "message", e.getMessage()));
        }
    }

    /**
     * Mark read all thông báo của buyer
     */
    @PostMapping("/read-all")
    public ResponseEntity<?> markAllRead(HttpServletRequest req) {
        try {
            Integer buyerId = (Integer) req.getAttribute("userId");
            if (buyerId == null) {
                return ResponseEntity.status(401)
                        .body(Map.of("ok", false, "message", "Not logged in"));
            }

            int rows = notificationService.markAllReadByBuyerId(buyerId);
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "rows", rows
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("ok", false, "message", e.getMessage()));
        }
    }
}