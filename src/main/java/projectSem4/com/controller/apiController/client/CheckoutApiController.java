package projectSem4.com.controller.apiController.client;


import java.util.List;
import java.util.Map;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RequestParam;

import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;

import projectSem4.com.dto.CheckCartItem;
import projectSem4.com.service.GHNService;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.PaymentService;
import projectSem4.com.service.admin.UserService;
import projectSem4.com.service.client.CheckoutService;
import projectSem4.com.service.client.CheckoutTokenService;
import projectSem4.com.service.client.OrderService;



@RestController
@RequestMapping("/api/checkout")
public class CheckoutApiController {
	@Autowired
	private CheckoutService checkoutService;

	@Autowired
	private OrderService orderService;

	@Autowired
	private PaymentService paymentService;
	
	@Autowired
	private UserService userService;

	@Autowired
	private JwtProvider jwtProvider;
	
	@Autowired
	private CheckoutTokenService cTService; 
	
	@Autowired
	private GHNService ghnService;

	private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

	// 🟢 Lấy dữ liệu checkout
	@PostMapping({"", "/"})
	public ResponseEntity<?> getCheckoutData(
	    HttpServletRequest request,
	    @RequestBody String cartDataJson) {
	    
	    Integer userId = (Integer) request.getAttribute("userId");
	    if (userId == null) {
	    	
	        return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
	    }
	    var user = userService.getUserById(userId);
	    if(cartDataJson == null) {
	    	return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", "No data."));
	    }

	    Map<String, Object> checkoutData = checkoutService.prepareCheckoutData(userId, cartDataJson);

	    var checkoutToken = jwtProvider.generateCheckoutToken(user);
//	    cTService.create(checkoutToken, 600); 
	    
	    checkoutData.put("checkoutToken", checkoutToken);
	    checkoutData.put("success", true);
	    return ResponseEntity.ok(checkoutData);
	}

	// 🟡 Đặt hàng COD
	@PostMapping("/placeOrder")
	public ResponseEntity<?> createOrder(@RequestBody CheckCartItem data, HttpServletRequest request) {
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var token = data.getToken();
		if("".equals(token) || token.isBlank()) {
		    return ResponseEntity.badRequest()
		        .body(Map.of("message", "Missing checkout token"));
		}
		if (jwtProvider.isTokenExpired(token)) {
		    return ResponseEntity.status(410)
		        .body(Map.of("message", "Checkout has expired"));
		}
    	Claims claims = jwtProvider.extractAllClaims(token);
        Integer tokenUserId = ((Number) claims.get("userId")).intValue();
        
        if (!userId.equals(tokenUserId)) {
            return ResponseEntity.status(403)
                .body(Map.of("message", "Invalid token"));
        }

//        String status = cTService.getStatus(token);
//
//        if (status == null) {
//            return ResponseEntity.status(410)
//                .body(Map.of("message", "Checkout has expired"));
//        }
//
//        if ("USED".equals(status)) {
//            return ResponseEntity.status(409)
//                .body(Map.of("message", "The order has already been submitted"));
//        }
//
//        if ("PROCESSING".equals(status)) {
//            return ResponseEntity.status(409)
//                .body(Map.of("message", "The order is currently being processed"));
//        }
//
//     // 1. Lock token
//        if (!cTService.markProcessing(token)) {
//            return ResponseEntity.status(409)
//                .body(Map.of("message", "The order is currently being processed"));
//        }
		Map<String, Object> result = orderService.placeOrderCOD(data, userId);
		 Boolean success = (Boolean) result.get("success");
		 if (!Boolean.TRUE.equals(success)) {
			    // rollback token
//			    cTService.rollback(token);

			    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
			        .body(Map.of(
			            "errors", result.get("errors") != null
			                ? result.get("errors")
			                : List.of("Place order failed")
			        ));
			}

	        // 3. Commit
//	        cTService.markUsed(token);

		return ResponseEntity.ok(result);
	}

	// 🔵 Tiếp tục thanh toán (VNPay / Momo / v.v)
	@PostMapping("/continue")
	public ResponseEntity<?> continuePayment(HttpServletRequest request, @RequestParam("orderId") String orderId) {
		try {
			var paymentUrl = paymentService.createOrReusePaymentUrl(orderId);
			return ResponseEntity.ok(paymentUrl);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("error", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.internalServerError()
					.body(Map.of("error", "An error occurred, please try again later", "success", false));
		}
	}

	// 🔴 Hủy đơn hàng
	@PostMapping("/cancel")
	public ResponseEntity<?> cancelOrder(HttpServletRequest request,
			@RequestParam("orderId") String orderId,
			@RequestParam(name = "reason", defaultValue = "tu huy") String reason ) {
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}

		try {
			var result = orderService.updateOrderStatusByBuyer(orderId, 4, reason);
			return ResponseEntity.ok(result);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.internalServerError()
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
	}

	// 🟢 Xác nhận đơn hàng
	@PostMapping("/confirm")
	public ResponseEntity<?> confirmOrder(HttpServletRequest request, @RequestParam("orderId") String orderId) {
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}

		try {
			var result = orderService.updateOrderStatusByBuyer(orderId, 5, null);
			return ResponseEntity.ok(result);
		} catch (IllegalStateException e) {
			return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success", false));
		} catch (Exception e) {
			return ResponseEntity.internalServerError()
					.body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
	}
	
	@PostMapping("/reorder")
    public ResponseEntity<?> reorder(@RequestParam(name = "orderId") String order, HttpServletRequest req){
    	try {
    		Integer userId = (Integer) req.getAttribute("userId");
			var a = orderService.reorderByOrderId(order, userId);
			return ResponseEntity.ok(a);
		} catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage(), "success" , false));
        } catch (Exception e) {
        	return ResponseEntity.status(500).body(Map.of("message", "An error occurred, please try again later", "success", false));
        }
    	
    	
    }
    @PostMapping("/shipping-fee") 
	public ResponseEntity<?> getfee(@RequestParam(name = "addressId") String addressId,@RequestParam(name = "shopId") Integer shopId, HttpServletRequest req){
		try {
			Integer userId = (Integer) req.getAttribute("userId");
			var user = userService.getUserById(userId);
			var rs = checkoutService.getShippingFeeDemo(shopId, addressId,  user);	
			if(rs >  0.0) {
				return ResponseEntity.ok(Map.of("success",true, "fee", rs));	
			}
			return ResponseEntity.ok(Map.of("success",false, "fee", rs));
					
		} catch (Exception e) {
			return ResponseEntity.status(500).body(Map.of("message", "An error occurred, please try again later", "success", false));
		}
		
		
	}
	
	

    
}
