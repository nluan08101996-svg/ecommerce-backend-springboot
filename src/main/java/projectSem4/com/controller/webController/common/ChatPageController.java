package projectSem4.com.controller.webController.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpSession;

@Controller
public class ChatPageController {

    @GetMapping("/seller/chat")
    public String sellerChatPage() {
        return "seller/sellerChat";
    }

    @GetMapping("/admin/chat")
    public String adminChatPage() {
        return "admin/adminChat";
    }

    @GetMapping("/client/chat")
    public String clientChatPage() {
        return "client/clientChat";
    }
    
    @GetMapping("/chat")
    public String chatRoot(HttpSession session) {
        String role = (String) session.getAttribute("role");
        if (role == null) return "redirect:/login";

        if (role.contains("ADMIN")) return "redirect:/admin/chat";
        if (role.contains("SELLER")) return "redirect:/seller/chat";
        return "redirect:/buyer/chat"; // nếu có buyer
    }
}
