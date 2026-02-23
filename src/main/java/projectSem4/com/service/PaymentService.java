package projectSem4.com.service;

import java.sql.Date;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.dto.PaymentDetailDTO;
import projectSem4.com.dto.PaymentStatistics;
import projectSem4.com.model.entities.Order;
import projectSem4.com.model.entities.Payment;
import projectSem4.com.model.entities.PaymentOrder;
import projectSem4.com.model.repositories.OrderRepository;
import projectSem4.com.model.repositories.PaymentOrderRepository;
import projectSem4.com.model.repositories.PaymentRepository;

@Service
public class PaymentService {
	@Autowired
	private PaymentRepository paymentRepo;

	@Autowired
	private OrderRepository orderRepo;
	
	@Autowired
	private VNPayService vnService;


	@Autowired
	private PaymentOrderRepository pORepo;

	@Transactional
	public Map<String, Object> createOrReusePaymentUrl(String orderId) {
		Order order = orderRepo.getOrderById(orderId);
		Map<String, Object> res = new HashMap<>();
		try {
			if (order == null) {
			    throw new IllegalArgumentException("Order does not exist");
			}

			// If the order has been paid, do not allow creating the link
			if (order.getStatus() == 1) {
			    throw new IllegalStateException("The order has been successfully paid");
			}
			if (order.getStatus() == 4) {
			    throw new IllegalStateException("The order has been cancelled");
			}
			// Lấy payment mới nhất
			Payment lastPayment = paymentRepo.findTopByOrderIdOrderByCreatedAtDesc(orderId);

			if (lastPayment != null) {
				switch (lastPayment.getStatus()) {
				case 0:
					// Nếu link cũ chưa hết hạn thì dùng lại
					if (lastPayment.getExpiredAt().isAfter(LocalDateTime.now())) {
						res.put("success", true);
						res.put("url", lastPayment.getPaymentUrl());
						return res;
					} else {
						lastPayment.setStatus(3);
						paymentRepo.updateStatus(lastPayment);
					}
					break;
				case 1:
					throw new IllegalStateException("The order has been paid successfully");
				case 2:
				case 3:
					// cho phép tạo mới
					break;
				}
			}
			// Tạo Payment mới
			Payment newPayment = new Payment();
			newPayment.setPaymentMethod("VNPAY");
			newPayment.setPaymentAmount(order.getTotalAmount());
			newPayment.setStatus(-1);
			newPayment.setCreatedAt(LocalDateTime.now());
			var transac = "PAY" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
			newPayment.setTransactionCode(transac);
			var a = paymentRepo.create(newPayment);
			if (a != 0) {
				PaymentOrder pO = new PaymentOrder();
				pO.setOrderId(orderId);
				pO.setPaymentId(a);

				pORepo.save(pO);
			} else {
				throw new IllegalArgumentException("Failed to create payment URL due to some reasons, please try again later");
			}
			// Gọi VNPay service tạo URL
			String paymentUrl = vnService.createPaymentUrl(newPayment.getPaymentAmount(), "Pay for the order #" + orderId,
					transac);
			newPayment.setPaymentUrl(paymentUrl);
			newPayment.setExpiredAt(LocalDateTime.now().plusMinutes(15));
			newPayment.setStatus(0);
			newPayment.setUpdatedAt(LocalDateTime.now());
			var rs = paymentRepo.updateUrl(newPayment);
			if(rs) {
				res.put("success", true);
				res.put("url", paymentUrl);
			} else {
				res.put("success", false); 
				res.put("message", "Payment request failed, please try again later."); 
			
			}		
			return res;
		} catch (Exception e) {
			e.printStackTrace();
			res.put("success", false); 
			res.put("message", "System error, please try again later"); 
			return res;
			
		}

	}

	public Map<String, Object> filterPaymentsByAdmin(int page, int size, Integer status, String paymentMethod, String transactionCode, Date fromDate, Date toDate){
		return paymentRepo.filterPaymentsByAdmin(page, size, status, paymentMethod, transactionCode, fromDate, toDate);
	}
	public PaymentStatistics calculatePaymentStatistics(Integer status, String paymentMethod, String transactionCode, Date fromDate, Date toDate){
		return paymentRepo.CalculatePaymentStatistics(status, paymentMethod, transactionCode,fromDate, toDate);
	}
	
	public PaymentDetailDTO getPaymentDetail(Integer id) {
		return paymentRepo.getPaymentDetail(id);
	}
}
