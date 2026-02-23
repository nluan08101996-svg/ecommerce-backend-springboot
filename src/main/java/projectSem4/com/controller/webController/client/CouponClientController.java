package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.enums.CouponEnums.CouponType;
import projectSem4.com.service.CouponService;
import java.util.List;

@Controller
@RequestMapping("/coupons")
public class CouponClientController {
	@Autowired
	private CouponService couponService;


	@GetMapping
	public String index(@RequestParam(value = "type", required = false, defaultValue = "PLATFORM") String typeParam,
			@RequestParam(value = "shopId", required = false) Integer shopId, // giữ nguyên param (không dùng cho SHOP
																				// nữa)
			HttpSession session, Model model) {
		CouponType type = parseType(typeParam);
		Integer userId = getSessionUserId(session);

		// ===================== LOAD LIST THEO TAB ĐANG XEM =====================
		List<Coupon> coupons;

		if (type == CouponType.SHOP) {
			// ✅ SHOW ALL SHOP COUPONS (không cần shopId)
			if (userId != null) {
				coupons = couponService.getAllUserUnusedByType("SHOP", userId);
			} else {
				coupons = couponService.getAllActiveShopCoupons(); // bạn đã dùng method này
			}
		} else {
			// PLATFORM/FREESHIP giữ nguyên
			if (userId != null) {
				coupons = couponService.getAllUserUnusedByType(type.name(), userId);
			} else {
				coupons = couponService.getByType(type.name(), null);
			}
		}

		// ===================== COUNT 3 LOẠI (để hiển thị badge) =====================
		int countPlatform;
		int countFreeship;
		int countShop;

		if (userId != null) {
			countPlatform = safeSize(couponService.getAllUserUnusedByType("PLATFORM", userId));
			countFreeship = safeSize(couponService.getAllUserUnusedByType("FREESHIP", userId));
			countShop = safeSize(couponService.getAllUserUnusedByType("SHOP", userId));
		} else {
			countPlatform = safeSize(couponService.getByType("PLATFORM", null));
			countFreeship = safeSize(couponService.getByType("FREESHIP", null));
			countShop = safeSize(couponService.getAllActiveShopCoupons());
		}

		model.addAttribute("coupons", coupons);
		model.addAttribute("type", type.name());
		model.addAttribute("shopId", shopId); // giữ nguyên
		model.addAttribute("userId", userId);

		// ✅ thêm 3 count để view dùng
		model.addAttribute("countPlatform", countPlatform);
		model.addAttribute("countFreeship", countFreeship);
		model.addAttribute("countShop", countShop);

		return "client/coupon/index";
	}

	@GetMapping("/api")
	@ResponseBody
	public List<Coupon> api(@RequestParam(value = "type", required = false, defaultValue = "PLATFORM") String typeParam,
			@RequestParam(value = "shopId", required = false) Integer shopId, HttpSession session) {
		CouponType type = parseType(typeParam);
		Integer userId = getSessionUserId(session);

		if (type == CouponType.SHOP) {
			if (userId != null)
				return couponService.getAllUserUnusedByType("SHOP", userId);
			return couponService.getAllActiveShopCoupons();
		}

		if (userId != null)
			return couponService.getAllUserUnusedByType(type.name(), userId);
		return couponService.getByType(type.name(), null);
	}

	private int safeSize(List<?> list) {
		return (list == null) ? 0 : list.size();
	}

	private CouponType parseType(String raw) {
		if (raw == null)
			return CouponType.PLATFORM;
		try {
			return CouponType.valueOf(raw.trim().toUpperCase());
		} catch (Exception e) {
			return CouponType.PLATFORM;
		}
	}

	private Integer getSessionUserId(HttpSession session) {
		if (session == null)
			return null;
		Object v = session.getAttribute("userId");
		if (v == null)
			return null;
		if (v instanceof Integer)
			return (Integer) v;
		try {
			return Integer.parseInt(String.valueOf(v));
		} catch (Exception e) {
			return null;
		}
	}
}
