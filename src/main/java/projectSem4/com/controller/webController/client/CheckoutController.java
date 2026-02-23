package projectSem4.com.controller.webController.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import projectSem4.com.controller.apiController.admin.UserApiController;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.ApiResponse;
import projectSem4.com.dto.CheckCartItem;
import projectSem4.com.dto.ValiOrderResult;
import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.enums.CheckoutErrorCode;
import projectSem4.com.model.modelViews.CartItemView;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.service.GHNService;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.PaymentAttemptService;
import projectSem4.com.service.PaymentService;
import projectSem4.com.service.VNPayService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.admin.UserService;
import projectSem4.com.service.client.CheckoutService;
import projectSem4.com.service.client.CheckoutTokenService;
import projectSem4.com.service.client.OrderService;

@Controller
@RequestMapping("checkout")
public class CheckoutController {

	@Autowired
	private CheckoutService checkoutService;

	@Autowired
	private OrderService orderService;

	@Autowired
	PaymentService paymentService;

	@Autowired
	private UserService userService;

	@Autowired
	private JwtProvider jwtProvider;
	@Autowired
	private CheckoutTokenService cTService;

	@GetMapping("")
	public String checkout(HttpServletRequest request, Model model, RedirectAttributes redirectAttrs,
			HttpSession session) {
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null)
			userId = 0;
		var user = userService.getUserById(userId);
		if (user == null) {
			return "redirect:/logout";
		}
		String cartDataJson = (String) session.getAttribute("req");
		if (cartDataJson == null || cartDataJson.isEmpty()) {
			redirectAttrs.addFlashAttribute("message", "Giỏ hàng của bạn trống hoặc đơn đã thanh toán");
			return "redirect:/cart"; // quay về trang giỏ hàng
		}

		Map<String, Object> checkoutData = checkoutService.prepareCheckoutData(userId, cartDataJson);

		var checkoutToken = jwtProvider.generateCheckoutToken(user);
//		cTService.create(checkoutToken, 600);
		model.addAttribute("checkoutToken", checkoutToken);
		model.addAllAttributes(checkoutData); // map -> model
		return "client/checkout";
	}

	@PostMapping("/place-order")
	@ResponseBody
	public ResponseEntity<?> placeOrder(@RequestBody CheckCartItem data, HttpServletRequest request,
			HttpSession session) {

		Integer userId = (Integer) request.getAttribute("userId");
		String token = data.getToken();

		// 1. Validate token
		if (token == null || token.isBlank()) {
			return ResponseEntity.badRequest()
					.body(ApiResponse.error(CheckoutErrorCode.MISSING_TOKEN.name(), "Missing checkout token"));
		}

		if (jwtProvider.isTokenExpired(token)) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
					.body(ApiResponse.error(CheckoutErrorCode.CHECKOUT_EXPIRED.name(), "Checkout has expired"));
		}

		Claims claims = jwtProvider.extractAllClaims(token);
		Integer tokenUserId = ((Number) claims.get("userId")).intValue();

		if (!userId.equals(tokenUserId)) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
					.body(ApiResponse.error(CheckoutErrorCode.TOKEN_INVALID.name(), "Invalid Token"));
		}

		// 2. Check checkout token status
//		String status = cTService.getStatus(token);

//		if (status == null) {
//			return ResponseEntity.status(HttpStatus.GONE)
//					.body(ApiResponse.error(CheckoutErrorCode.CHECKOUT_EXPIRED.name(), "Checkout has expired"));
//		}
//
//		if ("USED".equals(status)) {
//			return ResponseEntity.status(HttpStatus.CONFLICT)
//					.body(ApiResponse.error(CheckoutErrorCode.ALREADY_SUBMITTED.name(),
//							"The order has been submitted"
//					));
//		}
//
//		if ("PROCESSING".equals(status)) {
//			return ResponseEntity.status(HttpStatus.CONFLICT)
//					.body(ApiResponse.error(CheckoutErrorCode.ALREADY_SUBMITTED.name(),
//							"The order is being processed"
//					));
//
//		}
//
//		// 1. Lock token
//		if (!cTService.markProcessing(token)) {
//			return ResponseEntity.status(HttpStatus.CONFLICT)
//					.body(ApiResponse.error(CheckoutErrorCode.ALREADY_SUBMITTED.name(),
//							"Order is being processed"
//					));
//
//		}

		// 2. Place order
		var result = orderService.placeOrderCOD(data, userId);
		Boolean success = (Boolean) result.get("success");
		

		if (!Boolean.TRUE.equals(success)) {
			// rollback token
//			cTService.rollback(token);

			return ResponseEntity.badRequest().body(result);
		}

		// 3. Commit
//		cTService.markUsed(token);

		session.removeAttribute("checkoutToken");

		return ResponseEntity.ok(ApiResponse.success(result));
	}

	@PostMapping("/continue")
	@ResponseBody
	public ResponseEntity<?> continuePayment(@RequestParam(name = "orderId") String orderId) {
		// Check chống spam (nếu bật Redis thì nên để lại)
		// if (!paymentAttemptService.allowPayment(orderId)) {
		// return ResponseEntity.status(429).body("Bạn đã thử thanh toán lại quá nhiều
		// lần. Vui lòng thử sau 30 phút.");
		// }

		try {
			var rs = paymentService.createOrReusePaymentUrl(orderId);
			var check = (Boolean) rs.get("success");
			var paymentUrl = "";
			if (check) {
				paymentUrl = (String) rs.get("url");
			}
			return ResponseEntity.ok(Map.of("paymentUrl", paymentUrl));
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
		} catch (Exception e) {
			return ResponseEntity.status(500).body(Map.of("error", "An error occurred, please try again later"));
		}
	}

	@PostMapping("/cancel")
	@ResponseBody
	public ResponseEntity<?> cencalOrder(@RequestParam(name = "orderId") String orderId,
			@RequestParam(name = "reason") String reason) {

		try {
			var a = orderService.updateOrderStatusByBuyer(orderId, 4, reason);

			return ResponseEntity.ok(a);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.status(500)
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
	}

	@PostMapping("/confirm")
	@ResponseBody
	public ResponseEntity<?> confirmOrder(@RequestParam(name = "orderId") String order) {
		try {
			var a = orderService.updateOrderStatusByBuyer(order, 5, null);
			return ResponseEntity.ok(a);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.status(500)
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
	}

	@PostMapping("/reorder")
	@ResponseBody
	public ResponseEntity<?> reorder(@RequestParam(name = "orderId") String order, HttpServletRequest req) {
		try {
			Integer userId = (Integer) req.getAttribute("userId");
			var a = orderService.reorderByOrderId(order, userId);
			return ResponseEntity.ok(a);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.status(500)
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}

	}

	@PostMapping("/shipping-fee")
	@ResponseBody
	public ResponseEntity<?> getFee(@RequestBody Map<String, Object> body, HttpServletRequest req) {

		try {
			if (body == null || !body.containsKey("shopId") || !body.containsKey("addressId")) {
				return ResponseEntity.badRequest().body(Map.of("message", "Invalid data", "success", false));
			}

			Integer shopId = Integer.parseInt(body.get("shopId").toString());
			String addressId = body.get("addressId").toString();

			Integer userId = (Integer) req.getAttribute("userId");
			if (userId == null) {
				return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
						.body(Map.of("message", "Unauthorized", "success", false));
			}

			var user = userService.getUserById(userId);
			Double fee = checkoutService.getShippingFeeDemo(shopId, addressId, user);
			if (fee == null)
				fee = 0.0;

			return ResponseEntity.ok(Map.of("success", true, "fee", fee));

		} catch (Exception e) {
			e.printStackTrace(); // 🔥 RẤT QUAN TRỌNG khi debug
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
	}

	@GetMapping("/order_success")
	public String getMethodName(Model model) {
		return "client/orderSuccess";
	}
}
