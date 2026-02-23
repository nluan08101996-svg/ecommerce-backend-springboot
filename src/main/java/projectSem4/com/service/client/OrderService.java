package projectSem4.com.service.client;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDateTime;
import java.util.ArrayList;

import java.util.HashMap;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import projectSem4.com.dto.CheckCartItem;
import projectSem4.com.dto.RecentOrderDTO;
import projectSem4.com.dto.ShopCouponDto;
import projectSem4.com.dto.ValiOrderResult;
import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.BuyerNotification;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.entities.Order;
import projectSem4.com.model.entities.OrderDiscount;
import projectSem4.com.model.entities.OrderItem;
import projectSem4.com.model.entities.Payment;
import projectSem4.com.model.entities.PaymentOrder;
import projectSem4.com.model.entities.Shipment;
import projectSem4.com.model.enums.OrderStatus;
import projectSem4.com.model.enums.ShipmentStatus;
import projectSem4.com.model.modelViews.CartItemView;
import projectSem4.com.model.modelViews.OrderView;
import projectSem4.com.model.repositories.CartItemRepository;
import projectSem4.com.model.repositories.CartRepository;
import projectSem4.com.model.repositories.CouponRepository;
import projectSem4.com.model.repositories.FlashSaleItemRepository;
import projectSem4.com.model.repositories.OrderDiscountRepository;
import projectSem4.com.model.repositories.OrderItemRepository;
import projectSem4.com.model.repositories.OrderRepository;
import projectSem4.com.model.repositories.PaymentOrderRepository;
import projectSem4.com.model.repositories.PaymentRepository;
import projectSem4.com.model.repositories.PlatformEarningRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.model.repositories.ShipmentRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.model.repositories.UserRepository;
import projectSem4.com.model.repositories.WalletRepository;
import projectSem4.com.service.VNPayService;
import projectSem4.com.service.admin.BuyerNotificationService;
import projectSem4.com.service.admin.ShopNotificationService;

@Service
public class OrderService {

	@Autowired
	private OrderRepository orderRepo;

	@Autowired
	private OrderItemRepository oIRepository;

	@Autowired
	private CheckoutService checkService;

	@Autowired
	private CartItemRepository cartIRepo;
	@Autowired
	private CartRepository cartRepo;
	@Autowired
	private OrderDiscountRepository oDrepo;
	@Autowired
	private ShopRepository shopRepo;

	@Autowired
	private PaymentOrderRepository pORepo;

	@Autowired
	private PaymentRepository paymentRepo;

	@Autowired
	private VNPayService vnpayService;

	@Autowired
	private WalletRepository walletRepo;

	@Autowired
	private PlatformEarningRepository pERepo;

	@Autowired
	private ShipmentRepository shipmentRepo;
	@Autowired
	private FlashSaleItemRepository fSIRepo;
	@Autowired
	private ProductVariantRepository pVRepo;
	@Autowired
	private CartService cartService;
	@Autowired
	private CouponRepository couponRepo;
	@Autowired
	private ShopNotificationService shopNotiService;
	@Autowired
	private BuyerNotificationService buyerNotiService;
	@Autowired
	private UserRepository userRepo;
	

	private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
	
	private static final int MONEY_SCALE = 2;
	private static final RoundingMode RM = RoundingMode.HALF_UP;

	@Transactional
	public Map<String, Object> placeOrderCOD(CheckCartItem checkCartItem, Integer userId) {
		Map<String, Object> result = new HashMap<>();

		List<Long> cartItemIds = checkCartItem.getCartItemIds();
		List<ShopCouponDto> shopCoupons = checkCartItem.getShopCoupons();
		String idAddress = checkCartItem.getIdAddress();
		String methodPayment = checkCartItem.getMethodPayment(); // "COD" | "VNPAY" | ...

		// 1. Validate
		ValiOrderResult validationResult = checkService.validateOrder(cartItemIds, shopCoupons, userId, idAddress);

		if (!validationResult.isValid()) {
			result.put("success", false);
			result.put("errors", validationResult.getErrors());
			return result;
		}

		// 2. Insert order(s)
		Map<String, Object> insertResult = insertOrder(validationResult, userId, methodPayment);
		boolean isSuccess = Boolean.TRUE.equals(insertResult.get("success"));

		if (!isSuccess) {
			return insertResult;
		}
		

		// Nếu không phải COD → tạo link VNPAY
		if (!"COD".equalsIgnoreCase(methodPayment)) {
			Map<String, Object> res = new HashMap<>();
			var orderId = (String) insertResult.get("oredrId");
			try {
				var total = (BigDecimal) insertResult.get("total");
				var transacCode = (String) insertResult.get("transacCode");

				String vnpUrl = vnpayService.createPaymentUrl(total, "Pay for the order #" + transacCode, transacCode);
				var payment = new Payment();
				payment.setTransactionCode(transacCode);
				payment.setPaymentUrl(vnpUrl);
				payment.setExpiredAt(LocalDateTime.now().plusMinutes(15));
				payment.setUpdatedAt(LocalDateTime.now());
				var a = paymentRepo.updateUrl(payment);
				res.put("success", true);
				res.put("payment", true); // ✅ thêm cờ cho biết đã có link thanh toán
				res.put("url", vnpUrl);
				res.put("orderId", orderId);
				return res;
			} catch (Exception e) {
				e.printStackTrace();
				res.put("success", true); // ✅ vẫn coi là đặt hàng thành công
				res.put("payment", false); // nhưng chưa thanh toán
				res.put("orderId", orderId);
				res.put("message", "Đơn hàng đã được tạo nhưng lỗi khi khởi tạo thanh toán VNPAY. Vui lòng thử lại.");
				return res;
			}
		}

		return insertResult;
	}

	/**
	 * Hàm insert tạo order theo từng shop, apply: - shop coupon - platform coupon -
	 * freeship coupon - shippingFee Đồng thời insert OrderItem, OrderDiscount,
	 * Payment (nếu VNPAY) & xoá cart.
	 */
	@Transactional
	public Map<String, Object> insertOrder(ValiOrderResult validationResult, Integer userId, String methodPayment) {
		Map<String, Object> result = new HashMap<>();

		List<CartItemView> cartItems = validationResult.getCartItems();
		Map<Long, Coupon> shopCouponMap = validationResult.getShopCouponMap();
		Map<Long, Coupon> platformCouponMap = validationResult.getPlatformCouponMap();
		Map<Long, Coupon> freeshipCouponMap = validationResult.getFreeshipCouponMap();
		Map<Long, BigDecimal> shippingFees = validationResult.getShippingFeeMap();
		Address buyerAddress = validationResult.getBuyerAddress();

		// Group cart theo shop
		Map<Integer, List<CartItemView>> groupedCart = cartItems.stream()
				.collect(Collectors.groupingBy(CartItemView::getShopId));

		List<Map<String, Object>> ordersResult = new ArrayList<>();
		List<PaymentOrder> paymentOrders = new ArrayList<>();

		BigDecimal totalFull = BigDecimal.ZERO;
		String anyOrderId = null; // lưu 1 orderId (VD: order đầu tiên) để return cho client

		for (var entry : groupedCart.entrySet()) {
			BigDecimal subtotalShop = BigDecimal.ZERO;
			BigDecimal subtotalAfter;
			BigDecimal shopDiscount = BigDecimal.ZERO;
			BigDecimal platformDiscount = BigDecimal.ZERO;
			BigDecimal shippingFee = BigDecimal.ZERO;
			
			int shopIdInt = entry.getKey();
			var shop = shopRepo.findById(shopIdInt);

			if (shop == null) {
				result.put("success", false);
				throw new RuntimeException("Shop not found: " + shopIdInt);
			}

			Long shopId = (long) shopIdInt;
			List<CartItemView> items = entry.getValue();

			// Xác định order có flash sale không
			boolean hasFlashSale = items.stream().anyMatch(ci -> ci.getFlashSaleId() != null);

			// 1) Subtotal của shop
			subtotalShop = BigDecimal.ZERO;

			for (CartItemView ci : items) {
			    BigDecimal price = Optional.ofNullable(ci.getFlashSalePrice())
    	                .orElse(ci.getPrice());
			    BigDecimal qty = BigDecimal.valueOf(ci.getQuantity());

			    subtotalShop = subtotalShop.add(price.multiply(qty));
			}

			subtotalAfter = subtotalShop;

			// 2) Shop voucher

			Coupon shopVoucher = shopCouponMap.get(shopId);
			if (shopVoucher != null) {
				shopDiscount = calcDiscountAmount(shopVoucher, subtotalAfter);
				subtotalAfter = subtotalAfter.subtract(shopDiscount);
			}

			// 3) Platform voucher

			Coupon platformCoupon = platformCouponMap.get(shopId);
			if (platformCoupon != null) {
				platformDiscount = calcDiscountAmount(platformCoupon, subtotalAfter);
				subtotalAfter = subtotalAfter.subtract(platformDiscount);
			}

			// 4) Shipping + freeship
			
			shippingFee = shippingFees
			        .getOrDefault(shopId, BigDecimal.ZERO)
			        .setScale(2, RoundingMode.HALF_UP);
			BigDecimal freeshipDiscount = BigDecimal.ZERO;

			Coupon freeshipCoupon = freeshipCouponMap.get(shopId);
			if (freeshipCoupon != null) {
				freeshipDiscount = calcDiscountAmount(freeshipCoupon, shippingFee);
				// freeship không vượt quá tiền ship
				if(freeshipDiscount.compareTo(shippingFee) >= 0)
				freeshipDiscount = shippingFee;
			}

			// 5) Phân bổ discount về từng item
			Map<Integer, BigDecimal> totalItemDiscountMap = new HashMap<>();
			for (CartItemView ci : items) {
				 BigDecimal price = Optional.ofNullable(ci.getFlashSalePrice())
	    	                .orElse(ci.getPrice());
				 BigDecimal qty = BigDecimal.valueOf(ci.getQuantity());
				BigDecimal itemSubtotal = price.multiply(qty);
				
				BigDecimal ratio = subtotalShop.compareTo(BigDecimal.ZERO) > 0
				        ? itemSubtotal.divide(subtotalShop, 10, RoundingMode.HALF_UP)
				        : BigDecimal.ZERO;

				BigDecimal itemShopDiscount = shopDiscount.multiply(ratio);
				BigDecimal itemPlatformDiscount = platformDiscount.multiply(ratio);


				BigDecimal totalItemDiscount =
				        itemShopDiscount.add(itemPlatformDiscount)
				                        .setScale(2, RoundingMode.HALF_UP);

				totalItemDiscountMap.put(ci.getVariantId(), totalItemDiscount);
			}

			// 6) Tổng cho shop
			BigDecimal totalShop = subtotalAfter
			        .add(shippingFee)
			        .subtract(freeshipDiscount);
			if (totalShop.compareTo(BigDecimal.ZERO) <= 0)
				totalShop = BigDecimal.ZERO;
			totalShop = totalShop.setScale(2, RoundingMode.HALF_UP);
					
			// 7) Tạo order
			Order order = new Order();
			String orderId = "ORDER" + UUID.randomUUID().toString().replace("-", "").toUpperCase();

			order.setOrderId(orderId);
			order.setBuyerId(userId);
			order.setShopId(shopIdInt);
			order.setOrderDate(LocalDateTime.now());
			order.setTotalAmount(totalShop);
			order.setPaymentMethod(methodPayment);
			order.setShippingFee(shippingFee);
			order.setDeliveryAddressJson(buyerAddress);
			order.setStatus("COD".equalsIgnoreCase(methodPayment) ? 1 : 0); // 1: PENDING (đã đặt, chờ xử lý)
			order.setFlashSaleStatus(hasFlashSale ? 1 : 0);
			order.setRefund(BigDecimal.ZERO);

			Map<String, Object> resultOrder = orderRepo.createOrder(order);
			int rows = (int) resultOrder.get("rows");

			paymentOrders.add(new PaymentOrder(null, null, order.getOrderId()));

			if (rows <= 0) {
				result.put("success", false);
				throw new RuntimeException("Insert order failed for shopId: " + shopIdInt);
			}

			// Lưu 1 orderId bất kỳ để trả cho client (ví dụ dùng trong redirect)
			if (anyOrderId == null)
				anyOrderId = orderId;

			// 8) Tạo OrderItem
			for (CartItemView item : items) {
				try {
					OrderItem oi = new OrderItem();
					oi.setOrderId(order.getOrderId());
					oi.setProductVariantId(item.getVariantId());
					oi.setQuantity(item.getQuantity());

					BigDecimal unitPrice = Optional.ofNullable(item.getFlashSalePrice())
												.orElse(item.getPrice());
					oi.setUnitPrice(unitPrice);
					oi.setFlashSaleId(item.getFlashSaleId() != null ? item.getFlashSaleId() : 0);
					oi.setDiscountAllocated(totalItemDiscountMap.getOrDefault(item.getVariantId(), BigDecimal.ZERO));

					Map<String, Object> resultItem = oIRepository.createOrderItem(oi);
					int rowsItem = (int) resultItem.get("rows");
					if (rowsItem <= 0) {
						throw new RuntimeException("Insert OrderItem failed for variantId=" + item.getVariantId());
					}
					if (oi.getFlashSaleId() != 0) {
						var rs = fSIRepo.updateQuantity("plus", oi.getFlashSaleId(), item.getProductId(),
								item.getQuantity());
						if (!rs) {
							throw new RuntimeException(
									"Insert Flash sele item failed for variantId=" + item.getVariantId());
						}
					}
				} catch (Exception e) {
					// log lỗi chi tiết, rồi throw ra ngoài để rollback toàn bộ
					throw new RuntimeException("Lỗi khi insert order item : ", e);
				}
			}
			
			
			if ("COD".equals(methodPayment)) {
				var inven = orderRepo.updateStatusInven(order.getStatus(), order.getOrderId(), null);
				if (inven <= 0) {
					throw new RuntimeException("Insert inventory failed");
				}
				var buyer = userRepo.findById(userId);
				if(buyer != null) {
					var noti = shopNotiService.createNewOrderNotification(shopIdInt, buyer.getFullName(), orderId, orderId);
				}
				
			} 
			
				for (CartItemView item : items) {
					int deleted = cartIRepo.deleteCartItem(item.getCartId(), item.getVariantId());
					if (deleted < 0) {
						throw new RuntimeException("Delete CartItem failed for cartId=" + item.getCartId());
					}
				}

				
				try {
					if (shopVoucher != null && shopDiscount.compareTo(BigDecimal.ZERO) > 0) {
						OrderDiscount discount = new OrderDiscount();
						discount.setCouponId(shopVoucher.getCouponId());
						discount.setDiscountType(shopVoucher.getDiscountType());
						discount.setDiscountValue(shopDiscount);
						discount.setOrderId(order.getOrderId());
						discount.setCreatedAt(order.getOrderDate());
						oDrepo.createOrderDiscount(discount);
						couponRepo.uploadUsedCount("plus", shopVoucher.getCouponId());

					}
					if (platformCoupon != null && platformDiscount.compareTo(BigDecimal.ZERO) > 0) {
						OrderDiscount discount = new OrderDiscount();
						discount.setCouponId(platformCoupon.getCouponId());
						discount.setDiscountType(platformCoupon.getDiscountType());
						discount.setDiscountValue(platformDiscount);
						discount.setOrderId(order.getOrderId());
						discount.setCreatedAt(order.getOrderDate());
						oDrepo.createOrderDiscount(discount);
						couponRepo.uploadUsedCount("plus", platformCoupon.getCouponId());
					}
					if (freeshipCoupon != null && freeshipDiscount.compareTo(BigDecimal.ZERO) > 0) {
						OrderDiscount discount = new OrderDiscount();
						discount.setCouponId(freeshipCoupon.getCouponId());
						discount.setDiscountType(freeshipCoupon.getDiscountType());
						discount.setDiscountValue(freeshipDiscount);
						discount.setOrderId(order.getOrderId());
						discount.setCreatedAt(order.getOrderDate());
						oDrepo.createOrderDiscount(discount);
						couponRepo.uploadUsedCount("plus", freeshipCoupon.getCouponId());
					}
				} catch (Exception e) {
					throw new RuntimeException("Lỗi khi insert order discount: ", e);
				}

				Map<String, Object> singleOrder = new HashMap<>();
				singleOrder.put("orderId", order.getOrderId());
				singleOrder.put("shopId", shopIdInt);
				singleOrder.put("totalAmount", totalShop);
				ordersResult.add(singleOrder);

				totalFull = totalFull.add(totalShop);
				
			}
		totalFull = totalFull.setScale(2, RoundingMode.HALF_UP);
		if ("VNPAY".equals(methodPayment)){
			try {
				
					Payment payment = new Payment();
					payment.setCreatedAt(LocalDateTime.now());
					payment.setUpdatedAt(LocalDateTime.now());
					payment.setPaymentAmount(totalFull);
					payment.setPaymentMethod("VNPAY");
					payment.setStatus(-1);
					payment.setPaymentMethod(methodPayment);
					String transac = "PAY" + UUID.randomUUID().toString().replace("-", "").toUpperCase();
					payment.setTransactionCode(transac);

					Integer paymentId = paymentRepo.create(payment);
					if (paymentId != null) {
						for (PaymentOrder po : paymentOrders) {
							po.setPaymentId(paymentId);
							pORepo.save(po);
						}

						result.put("transacCode", transac);
					} else {
						result.put("success", false);
						throw new RuntimeException("Insert payments failed");
					}
				
			} catch (Exception e) {
				throw new RuntimeException("Lỗi khi insert payment: ", e);
			}
		}

		
		result.put("success", true);
		result.put("total", totalFull);
		result.put("orders", ordersResult);
		result.put("orderId", anyOrderId);
		return result;
	}

	/** Tính số tiền giảm từ coupon cho 1 baseAmount (subtotal hoặc shippingFee). */
	private BigDecimal calcDiscountAmount(Coupon coupon, BigDecimal baseAmount) {

	    if (coupon == null || baseAmount == null 
	            || baseAmount.compareTo(BigDecimal.ZERO) <= 0) {
	        return BigDecimal.ZERO;
	    }

	    String type = coupon.getDiscountType();

	    BigDecimal value = coupon.getDiscountValue() != null
	            ? coupon.getDiscountValue()
	            : BigDecimal.ZERO;

	    BigDecimal maxDiscount = coupon.getMaxDiscount() != null
	            ? coupon.getMaxDiscount()
	            : BigDecimal.ZERO;

	    BigDecimal discount;

	    if ("PERCENT".equalsIgnoreCase(type)) {
	        // value = 10 -> 10%
	        BigDecimal percent = value
	                .divide(BigDecimal.valueOf(100), 10, RM);

	        discount = baseAmount.multiply(percent);

	    } else {
	        // FIXED / AMOUNT
	        discount = value;
	    }

	    // Giới hạn maxDiscount
	    if (maxDiscount.compareTo(BigDecimal.ZERO) > 0
	            && discount.compareTo(maxDiscount) > 0) {
	        discount = maxDiscount;
	    }

	    // ❗ KHÔNG setScale ở đây
	    return discount;
	}

	/*
	 * ========================================================= CALCULATE TOTAL
	 * ONLY (không tạo đơn)
	 * =========================================================
	 */

	public Map<String, Object> calculateTotal(ValiOrderResult validationResult) {
		Map<String, Object> result = new HashMap<>();

		List<CartItemView> cartItems = validationResult.getCartItems();
		Map<Long, Coupon> shopCouponMap = validationResult.getShopCouponMap();
		Map<Long, Coupon> platformCouponMap = validationResult.getPlatformCouponMap();
		Map<Long, Coupon> freeshipCouponMap = validationResult.getFreeshipCouponMap();
		Map<Long, BigDecimal> shippingFees = validationResult.getShippingFeeMap();

		Map<Integer, List<CartItemView>> groupedCart = cartItems.stream()
				.collect(Collectors.groupingBy(CartItemView::getShopId));

		BigDecimal grandTotal = BigDecimal.ZERO;
		List<Map<String, Object>> shopTotals = new ArrayList<>();

		for (var entry : groupedCart.entrySet()) {
			int shopIdInt = entry.getKey();
			Long shopId = (long) shopIdInt;
			List<CartItemView> items = entry.getValue();

			BigDecimal subtotalShop = items.stream()
			        .map(ci -> {
			            BigDecimal price = Optional.ofNullable(ci.getFlashSalePrice())
			                    .orElse(ci.getPrice());
			            BigDecimal qty = BigDecimal.valueOf(ci.getQuantity());
			            return price.multiply(qty);
			        })
			        .reduce(BigDecimal.ZERO, BigDecimal::add);

			BigDecimal shopDiscount = BigDecimal.ZERO;
			Coupon shopVoucher = shopCouponMap.get(shopId);
			if (shopVoucher != null) {
				shopDiscount = calcDiscountAmount(shopVoucher, subtotalShop);
			}

			BigDecimal platformDiscount = BigDecimal.ZERO;
			Coupon platformCoupon = platformCouponMap.get(shopId);
			if (platformCoupon != null) {
				platformDiscount = calcDiscountAmount(platformCoupon, subtotalShop);
			}

			BigDecimal shippingFee = shippingFees.getOrDefault(shopId, BigDecimal.ZERO);
			BigDecimal freeshipDiscount = BigDecimal.ZERO;
			Coupon freeshipCoupon = freeshipCouponMap.get(shopId);
			if (freeshipCoupon != null) {
				freeshipDiscount = calcDiscountAmount(freeshipCoupon, shippingFee);
				if (freeshipDiscount.compareTo(shippingFee) > 0) {
				    freeshipDiscount = shippingFee;
				}			
				}

			BigDecimal totalShop = subtotalShop
			        .subtract(shopDiscount)
			        .subtract(platformDiscount)
			        .add(shippingFee)
			        .subtract(freeshipDiscount);
			if (totalShop.compareTo(BigDecimal.ZERO) < 0) {
			    totalShop = BigDecimal.ZERO;
			}

			grandTotal = grandTotal.add(totalShop);

			Map<String, Object> shopResult = new HashMap<>();
			shopResult.put("shopId", shopIdInt);
			shopResult.put("subtotal", subtotalShop);
			shopResult.put("shopDiscount", shopDiscount);
			shopResult.put("platformDiscount", platformDiscount);
			shopResult.put("shippingFee", shippingFee);
			shopResult.put("freeshipDiscount", freeshipDiscount);
			shopResult.put("totalShop", totalShop);

			shopTotals.add(shopResult);
		}

		result.put("success", true);
		result.put("grandTotal", grandTotal);
		result.put("shops", shopTotals);
		
		
		return result;
	}

	public Map<String, Object> fillterOrderByShopId(int page, int size, String keyword, Date date, String status,
			String payment, int userId) {
		if (userId <= 0) {
			return Map.of("orders", List.of());

		}
		var shop = shopRepo.findByUserId(userId);
		if (shop == null) {
			return Map.of("orders", List.of());
		}
		return orderRepo.fillterOrderByShopId(page, size, keyword, date, status, payment, shop.getShopId());
	}

	public int updateStatusOrder(String orderId, int status) {

		return orderRepo.updateStatusInven(status, orderId, null);
	}

	public int updateStatusPaymentSuccess(String transactionCode, int status) {
		return orderRepo.updateStatusPaymentSuccess(transactionCode, status);
	}

	@Transactional
	public boolean updateStatusByShipment(int status, String orderId, String reason) {
		try {

			// 3) Validate order
			var order = orderRepo.getOrderById(orderId);
			if (order == null)
				throw new RuntimeException("Update failed: order not found");

			if (status == 4) {
				int result = orderRepo.updateStatusInven(status, orderId, reason);

				if (result <= 0)
					throw new RuntimeException("Update status failed");
				var coupons = couponRepo.getCouponByOId(orderId);
				if (coupons != null) {
					var rs = couponRepo.uploadUsedCountAll("subtraction", coupons);
					if (!rs) {
						throw new RuntimeException("Update status failed");
					}
				}
				if (order.getFlashSaleStatus() == 1) {
					var oItem = oIRepository.getByOrderID(orderId);
					if (oItem != null) {
						oItem.stream().forEach(o -> {
							if (o.getFlashSaleId() != 0) {
								var pro = pVRepo.findById(o.getProductVariantId());
								if (pro != null) {
									var rs = fSIRepo.updateQuantity("subtraction", o.getFlashSaleId(),
											pro.getProductId(), o.getQuantity());
									if (!rs) {
										throw new RuntimeException("Update Flash sele item failed");
									}
								} else {
									throw new RuntimeException("Variant not found");
								}

							}
						});
					}
				}

				if ("VNPAY".equals(order.getPaymentMethod())) {
					var payment = paymentRepo.findTopByOrderIdByPaid(orderId);
					var refundAmount = order.getTotalAmount();
					if (payment != null) {
					 var amount = payment.getRefundAmount().add(refundAmount);
		 		    	BigDecimal lostFreeShip = order.getShippingFee();
		 	    		var discountFreeship = oDrepo.getOrderDiscountByTypeCoupon(order.getOrderId(), "FREESHIP");

		 	    		if (discountFreeship != null) {
		 	    			lostFreeShip =  lostFreeShip.add(discountFreeship.getDiscountValue());
		 	    		}
					   if(amount.add(lostFreeShip).compareTo(payment.getPaymentAmount()) >= 0) {
				    		amount = payment.getPaymentAmount().subtract(lostFreeShip);
				    		payment.setStatus(4);
					   } else {
						   amount = amount.subtract(lostFreeShip);
					   }
					   payment.setRefundAmount(amount);
					   var  rs = paymentRepo.updateRefundAmount(payment);
					   if(!rs) {
			                throw new RuntimeException("Cannot update payment");
			            }
				   }
				}
				
			}
			if (status == 5) {
				int result = orderRepo.updateStatusInven(status, orderId, null);
				if (result <= 0)
					throw new RuntimeException("Update status failed");

			}
			var strStatus = ShipmentStatus.fromValue(status);
			var noti = buyerNotiService.createOrderStatusUpdateNotification(order.getBuyerId(), orderId, strStatus.getLabel());
			return true;

		} catch (Exception ex) {

			// FORCE rollback
			TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
			return false;
		}
	}

	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> updateOrderStatusByShop(String orderId, String newStatus, int userId, String note) {

		Map<String, Object> res = new HashMap<>();

		try {

			// 1) Validate status
			if (!"PROCESSING".equals(newStatus) && !"SHIPPED".equals(newStatus) && !"CANCELLED".equals(newStatus)) {

				throw new RuntimeException("Update status failed: invalid status");
			}

			// 2) Validate shop
			var shop = shopRepo.findByUserId(userId);
			if (shop == null)
				throw new RuntimeException("Update failed: shop not found");

			// 3) Validate order

			var order = orderRepo.getOrderByShop(orderId, shop.getShopId());
			if (order == null)
				throw new RuntimeException("Update failed: order not found");

			int statusCode = OrderStatus.safeGetCode(newStatus);
			if (statusCode == -1)
				throw new RuntimeException("Update failed: unknown status code");

			// Note required when cancel
			if (statusCode == 4 && (note == null || note.isBlank()))
				throw new RuntimeException("Please enter cancel reason");

			var currentStatus = order.getStatus();
			var currentStr = OrderStatus.fromCode(currentStatus);

			// -------------------------
			// PROCESSING
			// -------------------------
			if ("PROCESSING".equals(newStatus)) {
				if (currentStatus != 1)
					throw new RuntimeException("Cannot update " + newStatus + " from " + currentStr);

				int result = orderRepo.updateStatusInven(statusCode, orderId, null);

				if (result <= 0)
					throw new RuntimeException("Update PROCESSING failed");

				res.put("success", true);
				res.put("message", "Order updated successfully");
				return res;
			}

			// -------------------------
			// SHIPPED
			// -------------------------
			if ("SHIPPED".equals(newStatus)) {
				if (currentStatus != 2)
					throw new RuntimeException("Cannot update " + newStatus + " from " + currentStr);

				int result = orderRepo.updateStatusInven(statusCode, orderId, null);
				if (result <= 0)
					throw new RuntimeException("Update SHIPPED failed (DB)");

				// Insert shipment
				var shipment = new Shipment();

				Address shopAd = Optional.ofNullable(shop.getAddress()).filter(a -> !a.trim().isEmpty()).map(a -> {
					try {
						return mapper.readValue(a, Addresses.class).getShopAddresses().getWarehouseAddress();
					} catch (Exception e) {
						return null;
					}
				}).orElse(null);

				var add = order.getDeliveryAddressJson();

				shipment.setPickupAddress(shopAd.getStreet() + ", " + shopAd.getWardName() + ", "
						+ shopAd.getDistrictName() + ", " + shopAd.getProvinceName());

				shipment.setDeliveryAddress(add.getStreet() + ", " + add.getWardName() + ", " + add.getDistrictName()
						+ ", " + add.getProvinceName());

				shipment.setShipmentId("SHP" + UUID.randomUUID().toString().replace("-", "").toUpperCase());

				boolean inserted = shipmentRepo.insertByOrder(shipment, order.getBuyerId(), orderId);
				if (!inserted)
					throw new RuntimeException("Shipment insert failed");

				res.put("success", true);
				res.put("message", "Order updated successfully");
				return res;
			}

			// -------------------------
			// CANCELLED
			// -------------------------
			if ("CANCELLED".equals(newStatus)) {
				if (currentStatus != 1)
					throw new RuntimeException("Cannot update CANCELLED from " + currentStr);
				int result = orderRepo.updateStatusInven(statusCode, orderId, note);

				if (result <= 0)
					throw new RuntimeException("Cancel failed");
				var coupons = couponRepo.getCouponByOId(orderId);
				if (coupons != null) {
					var rs = couponRepo.uploadUsedCountAll("subtraction", coupons);
					if (!rs) {
						throw new RuntimeException("Cancel failed");
					}
				}
				if (order.getFlashSaleStatus() == 1) {
					var oItem = oIRepository.getByOrderID(orderId);
					if (oItem != null) {
						oItem.stream().forEach(o -> {
							if (o.getFlashSaleId() != 0) {
								var pro = pVRepo.findById(o.getProductVariantId());
								if (pro != null) {
									var rs = fSIRepo.updateQuantity("subtraction", o.getFlashSaleId(),
											pro.getProductId(), o.getQuantity());
									if (!rs) {
										throw new RuntimeException("Update Flash sele item failed");
									}
								} else {
									throw new RuntimeException("Variant not found");
								}

							}
						});
					}
				}

				if ("VNPAY".equals(order.getPaymentMethod())) {		
					var payment = paymentRepo.findTopByOrderIdByPaid(orderId);
					var refundAmount = order.getTotalAmount();
					if (payment != null) {
					 var amount = payment.getRefundAmount().add(refundAmount);
					   payment.setRefundAmount(amount);
					   var rs = paymentRepo.updateRefundAmount(payment);
					   if(!rs) {
			                throw new RuntimeException("Cannot update payment");
			            }
				   }
				}
				

				var noti = buyerNotiService.createOrderStatusUpdateNotification(order.getBuyerId(), orderId, newStatus);
				res.put("success", true);
				res.put("message", "Order updated successfully");
				return res;
			}

			throw new RuntimeException("Invalid transition");

		} catch (Exception ex) {

			// FORCE rollback
			TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();

			res.put("success", false);
			res.put("message", ex.getMessage());
			return res;
		}
	}

	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> updateOrderStatusByBuyer(String orderId, int status, String node) {
		Map<String, Object> res = new HashMap<>();
		try {
			if (status != 4 && status != 5) {
				throw new RuntimeException("Invalid transition");
			}

			var order = orderRepo.getOrderById(orderId);
			if (order == null) {
				throw new RuntimeException("Update status failed, The order does not exist. ");
			}
			var statusNew = OrderStatus.fromCode(status);
			var statusStr = OrderStatus.fromCode(order.getStatus());
			var statusOld = order.getStatus();

			// Deliver
			if (statusOld == 3) {
				if (status == 5) {
					var result = orderRepo.updateStatusInven(status, order.getOrderId(), null);
					if (result > 0) {

						res.put("success", true);
						res.put("message", "Update status " + statusNew + " success.");
					} else {
						res.put("success", false);
						res.put("message", "Update status " + statusNew + " failed.");
					}
					return res;
				}

			}
			// Cancel
			if (statusOld == 1 || statusOld == 2 || statusOld == 0) {
				if (status == 4) {
					if (node == null) {
						res.put("success", false);
						res.put("message", "Please enter reason for cancel order");
						return res;
					}

					var result = orderRepo.updateStatusInven(status, order.getOrderId(), node);
					if (result > 0) {
						var payment = paymentRepo.findTopByOrderIdByPaid(orderId);
						if (payment != null) {
							var rs = false;
							var amount = payment.getRefundAmount().add(order.getTotalAmount()).setScale(2, RoundingMode.HALF_UP);
							
							payment.setRefundAmount(amount);
							if(payment.getStatus() == 1) {
								 rs = paymentRepo.updateRefundAmount(payment);
							} else {
								payment.setStatus(2);
								 rs = paymentRepo.updateStatus(payment);
							}
							
							if (!rs) {
								throw new RuntimeException("Update payment failed.");
							}
						}
						var coupons = couponRepo.getCouponByOId(orderId);
						if (coupons != null) {
							var rs = couponRepo.uploadUsedCountAll("subtraction", coupons);
							if (!rs) {
								throw new RuntimeException("Update coupons failed.");
							}
						}
						if (order.getFlashSaleStatus() == 1) {
							var oItem = oIRepository.getByOrderID(orderId);
							if (oItem != null) {
								oItem.stream().forEach(o -> {
									if (o.getFlashSaleId() != 0) {
										var pro = pVRepo.findById(o.getProductVariantId());
										if (pro != null) {
											var rs = fSIRepo.updateQuantity("subtraction", o.getFlashSaleId(),
													pro.getProductId(), o.getQuantity());
											if (!rs) {
												throw new RuntimeException("Update Flash sele item failed");
											}
										} else {
											throw new RuntimeException("Variant not found");
										}

									}
								});
							}
						}

						res.put("success", true);
						res.put("message", "Update status " + statusNew + " success.");

					} else {
						res.put("success", false);
						res.put("message", "Update status " + statusNew + " failed.");
					}
					return res;
				}
			}

			res.put("success", false);
			res.put("message", "Cann't update " + statusNew + " to " + statusStr);
			return res;
		} catch (Exception e) {
			TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
			e.printStackTrace();
			res.put("success", false);
			res.put("message", e.getMessage());
			return res;
		}

	}

	public OrderView getOrderItemByOrderId(String orderId) {
		return orderRepo.getOrderViewByOrderId(orderId);
	}

	public OrderView getOrderItemByShipmentId(String shipmentId) {
		return orderRepo.getOrderViewByShipmentId(shipmentId);
	}

	public Map<String, Object> getAllByStatusUserId(int userId, String status, int pageIndex, int pageSize) {

		Integer statusInt = STATUS_MAP.getOrDefault(status, null);
		return orderRepo.getOrderViewByUserId(userId, statusInt, pageIndex, pageSize);
	}

	private static final Map<String, Integer> STATUS_MAP = Map.of("UNPAID", 0, "PENDING", 1, "PROCESSING", 2,
			"SHIPPING", 3, "CANCELLED", 4, "DELIVERED", 5, "REFUNDED", 8);

	public Double getTotalRevenue() {
		Double revenue = orderRepo.getTotalRevenue();
		return revenue != null ? revenue : 0.0;
	}

	public Double getRevenueGrowth() {
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime lastWeekStart = now.minusWeeks(2);
		LocalDateTime lastWeekEnd = now.minusWeeks(1);
		LocalDateTime thisWeekStart = now.minusWeeks(1);

		Double lastWeekRevenue = orderRepo.getTotalRevenueByDateRange(lastWeekStart, lastWeekEnd);
		Double thisWeekRevenue = orderRepo.getTotalRevenueByDateRange(thisWeekStart, now);

		if (lastWeekRevenue == null || lastWeekRevenue == 0)
			return 0.0;
		if (thisWeekRevenue == null)
			thisWeekRevenue = 0.0;

		return Math.round(((thisWeekRevenue - lastWeekRevenue) / lastWeekRevenue) * 100 * 10.0) / 10.0;
	}

	public Long countOrders() {
		return orderRepo.countAllOrders();
	}

	public Long countPendingOrders() {
		return orderRepo.countPendingOrders();
	}

	public List<RecentOrderDTO> getRecentOrders(int limit) {
		return orderRepo.findRecentOrders(limit);
	}

	public Map<String, Object> reorderByOrderId(String orderId, int userId) {
		Map<String, Object> res = new HashMap<>();

		try {
			if (orderId == null) {
				res.put("success", false);
				res.put("message", "Order not found");
				return res;
			}

			var order = orderRepo.getOrderViewByOrderId(orderId);
			if (order == null) {
				res.put("success", false);
				res.put("message", "Order not found");
				return res;
			}

			if (order.getItems() == null || order.getItems().isEmpty()) {
				res.put("success", false);
				res.put("message", "These products are no longer available.");
				return res;
			}

			// 👉 Danh sách kết quả
			List<Map<String, Object>> addedItems = new ArrayList<>();
			List<Map<String, Object>> outOfStockItems = new ArrayList<>();

			for (var item : order.getItems()) {
				Map<String, Object> result = (Map<String, Object>) cartService.addToCart(item.getQuantity(), // nên dùng
																												// quantity
																												// cũ
						item.getProductVariantId(), userId);

				Boolean success = (Boolean) result.get("success");

				Map<String, Object> productInfo = new HashMap<>();
				productInfo.put("productVariantId", item.getProductVariantId());
				productInfo.put("productName", item.getProductVariantName()); // nếu có

				if (Boolean.TRUE.equals(success)) {
					addedItems.add(productInfo);
				} else {
					outOfStockItems.add(productInfo);
				}
			}

			// 👉 Trả kết quả
			res.put("success", !addedItems.isEmpty());
			res.put("addedItems", addedItems);
			res.put("outOfStockItems", outOfStockItems);

			if (!addedItems.isEmpty() && !outOfStockItems.isEmpty()) {
				res.put("message", "Some products were added to cart. Some are out of stock.");
			} else if (!addedItems.isEmpty()) {
				res.put("message", "Products added to cart successfully.");
			} else {
				res.put("message", "All products are out of stock.");
			}

			return res;

		} catch (Exception e) {
			e.printStackTrace();
			res.put("success", false);
			res.put("message", "System error, please try again later.");
			return res;
		}
	}

	/**
	 * Đếm số đơn hàng của shop trong khoảng thời gian
	 */
	public int countOrdersByShopAndDateRange(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
		return orderRepo.countByShopIdAndDateRange(shopId, startDate, endDate);
	}

	/**
	 * Đếm số đơn hàng theo trạng thái
	 */
	public int countOrdersByShopAndStatus(Integer shopId, int status) {
		return orderRepo.countByShopIdAndStatus(shopId, status);
	}

	/**
	 * Lấy danh sách đơn hàng gần đây
	 */
	public List<OrderView> getRecentOrdersByShop(Integer shopId, int limit) {
		List<OrderView> orders = orderRepo.findRecentOrdersByShop(shopId, limit);
		return orders;
	}

	/**
	 * Đếm số khách hàng unique
	 */
	public int countUniqueCustomers(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
		return orderRepo.countDistinctBuyersByShopAndDateRange(shopId, startDate, endDate);
	}

	/**
	 * Lấy thông tin chi tiết đơn hàng
	 */
	public Order getOrderById(String orderId) {
		return orderRepo.getOrderById(orderId);
	}
}