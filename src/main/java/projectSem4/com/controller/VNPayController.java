package projectSem4.com.controller;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.view.RedirectView;
import projectSem4.com.controller.apiController.admin.CategoryApiController;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.ValiOrderResult;
import projectSem4.com.model.repositories.PaymentRepository;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.VNPayService;
import projectSem4.com.service.client.OrderService;

@Controller
public class VNPayController {

	@Autowired
	private  VNPayService vnPayService;

	@GetMapping("/vnpay-return")
	public void vnpayReturn(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Map<String, String> fields = new HashMap<>();
		for (Enumeration<String> params = request.getParameterNames(); params.hasMoreElements();) {
			String fieldName = params.nextElement();
			String fieldValue = request.getParameter(fieldName);
			if (fieldValue != null && fieldValue.length() > 0) {
				fields.put(fieldName, fieldValue);
			}
		}

		String responseCode = fields.get("vnp_ResponseCode");
		String transactionStatus = fields.get("vnp_TransactionStatus");
		String paymentId = fields.get("vnp_TxnRef");

		if ("00".equals(responseCode) && "00".equals(transactionStatus)) {
			// redirect về domain của bạn kèm status
			response.sendRedirect("http://localhost:8989/payment/result?status=success&orderId=" + paymentId);
		} else {
			response.sendRedirect("http://localhost:8989/payment/result?status=fail&orderId=" + paymentId);
		}
	}

	@GetMapping("/payment/result")
	public String paymentResult(@RequestParam("status") String status, @RequestParam(value = "orderId",required = false) String orderId,
			Model model) {
		model.addAttribute("orderId", orderId);

		if ("success".equals(status)) {
			model.addAttribute("message", "Thanh toán thành công!");
			return "client/checkoutSuccess";
		} else {
			model.addAttribute("message", "Thanh toán thất bại hoặc bị hủy.");
			return "client/checkoutFail";
		}
	}

	@RequestMapping(value = "/vnpay-ipn", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public Map<String, String> vnpayIpn(HttpServletRequest request) {
		return vnPayService.vnpayIpn(request);
	}

}
