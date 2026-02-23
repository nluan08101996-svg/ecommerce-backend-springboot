package projectSem4.com.controller.webController.seller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.RegisterSalesDTO;
import projectSem4.com.service.admin.UserService;
import projectSem4.com.service.seller.RegisterSellingService;

@Controller
@RequestMapping("registerSeller")
public class RegisterSellingController {

	@Autowired
	private UserService userService;

	@Autowired
	private RegisterSellingService rSService;

	@GetMapping({ "", "/" })
	public String newShop(HttpServletRequest request, HttpServletResponse response, Model model) {
		var userIdStr = request.getAttribute("userId");

		int userId;
		if (userIdStr instanceof Number n) {
			userId = n.intValue();
		} else {
			return "redirect:/login";
		}

		var user = userService.getUserById(userId);
		if (user == null) {
			return "redirect:/login";
		}

		// Chia roles
		String rolesS = user.getRoleId(); // "BUYER,SELLER"
		List<String> roles = new ArrayList<>(Arrays.asList(rolesS.split(",")));

		// Nếu đã là SELLER → redirect thẳng
		if (roles.contains("SELLER")) {
			return "redirect:/seller/profile";
		}

		model.addAttribute("user", user);
		return "seller/registerForSelling";
	}

	@PostMapping("/create")
	@ResponseBody
	public ResponseEntity<?> createShop(@RequestBody RegisterSalesDTO dto, HttpServletRequest request) {
		Map<String, Object> result = rSService.createShop(dto, request);

		if (!(boolean) result.get("success")) {
			return ResponseEntity.badRequest().body(result);
		}
		return ResponseEntity.ok(result);
	}
}
