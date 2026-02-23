package projectSem4.com.controller.apiController.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.enums.CouponEnums.CouponType;
import projectSem4.com.service.CouponService;

@RestController
@RequestMapping("/api/coupons")
public class CouponApiController {
	@Autowired
    private CouponService couponService;

    /**
     * API lấy danh sách coupon theo tab (PLATFORM / FREESHIP / SHOP)
     */
    @GetMapping({"","/"})
    public ResponseEntity<?> getCoupons(
            @RequestParam(name = "type", required = false, defaultValue = "PLATFORM") String typeParam,
            @RequestParam(name = "shopId", required = false) Integer shopId,
            HttpServletRequest request) {

        CouponType type = parseType(typeParam);
        Integer userId = (Integer) request.getAttribute("userId");
        List<Coupon> coupons;

        // ===================== LOAD LIST =====================
        if (type == CouponType.SHOP) {
            if (userId != null) {
                coupons = couponService.getAllUserUnusedByType("SHOP", userId);
            } else {
                coupons = couponService.getAllActiveShopCoupons();
            }
        } else {
            if (userId != null) {
                coupons = couponService.getAllUserUnusedByType(type.name(), userId);
            } else {
                coupons = couponService.getByType(type.name(), null);
            }
        }

        // ===================== COUNT BADGE =====================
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

        // ===================== RESPONSE =====================
        Map<String, Object> response = new HashMap<>();
        response.put("type", type.name());
        response.put("userId", userId);
        response.put("shopId", shopId);
        response.put("coupons", coupons);

        response.put("countPlatform", countPlatform);
        response.put("countFreeship", countFreeship);
        response.put("countShop", countShop);

        return ResponseEntity.ok(response);
    }

    // ===================== UTILS =====================

    private int safeSize(List<?> list) {
        return (list == null) ? 0 : list.size();
    }

    private CouponType parseType(String raw) {
        if (raw == null) return CouponType.PLATFORM;
        try {
            return CouponType.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            return CouponType.PLATFORM;
        }
    }


	@GetMapping("/voucherShop/{idShop}")
	public ResponseEntity<?> getCouponShop(@PathVariable(name = "idShop") Integer idShop) {
		 if (idShop == null) {
	            return ResponseEntity.badRequest().body("Shop ID is required");
	        }
		 var coupons = couponService.getByShop(idShop);
	        return ResponseEntity.ok(Map.of("coupons", coupons));
	}
	
	@GetMapping("/voucherPlatfrom")
    public ResponseEntity<?> loadVoucherShop() {
		var coupons = couponService.getByType("PLATFORM", null);
        return ResponseEntity.ok(Map.of("coupons", coupons));
    }
	@GetMapping("/freeShip")
    public ResponseEntity<?> loadVoucherFreeship() {
		var coupons = couponService.getByType("FREESHIP", null);
        return ResponseEntity.ok(Map.of("coupons", coupons));
    }
}
