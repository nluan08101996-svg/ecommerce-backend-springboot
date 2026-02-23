package projectSem4.com.controller.webController.admin;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import projectSem4.com.dto.CouponForm;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.enums.CouponEnums.CouponType;
import projectSem4.com.service.CouponService;

import java.util.List;

@Controller
@RequestMapping("/admin/coupons")
public class AdminCouponController {

	private final CouponService service;

	public AdminCouponController(CouponService service) {
		this.service = service;
	}

	// ================= Helpers =================

	@SuppressWarnings("unchecked")
	private boolean hasRole(HttpSession session, String r) {
		Object o = session.getAttribute("roles");
		if (o instanceof List<?>) {
			for (Object it : (List<?>) o) {
				if (it != null && String.valueOf(it).toUpperCase().contains(r))
					return true;
			}
		}
		Object one = session.getAttribute("role");
		return (one != null && String.valueOf(one).toUpperCase().contains(r));
	}

	/**
	 * ✅ Ưu tiên ADMIN nếu user có cả ADMIN và SELLER
	 */
	private boolean isAdmin(HttpSession session) {
		return hasRole(session, "ADMIN");
	}

	private boolean isSeller(HttpSession session) {
		return hasRole(session, "SELLER");
	}

	private Integer getSessionShopId(HttpSession session) {
		Object s = session.getAttribute("shopId");
		if (s == null)
			return null;
		if (s instanceof Number)
			return ((Number) s).intValue();
		if (s instanceof String) {
			try {
				String str = ((String) s).trim();
				if (str.isBlank())
					return null;
				return Integer.parseInt(str);
			} catch (Exception ignored) {
				return null;
			}
		}
		return null;
	}

	/**
	 * RULE: - Nếu có ADMIN => dùng shopIdParam (admin được chọn shopId hoặc null =>
	 * sàn) - Nếu không có ADMIN nhưng có SELLER => shopId lấy từ session - else =>
	 * shopIdParam
	 */
	private Integer resolveShopId(Integer shopIdParam, HttpSession session) {
		if (isAdmin(session))
			return shopIdParam; // ✅ ưu tiên admin
		if (isSeller(session))
			return getSessionShopId(session);
		return shopIdParam;
	}

	private String normMode(String mode) {
		String m = (mode == null) ? "PLATFORM" : mode.trim().toUpperCase();
		return ("FREESHIP".equals(m) ? "FREESHIP" : "PLATFORM");
	}

	private void applyEditModeRules(CouponForm f, String mode) {
		// UI toggle mode => keep couponType synced
		f.setCouponType(mode);

		// FREESHIP rule: force AMOUNT + no maxDiscount
		if ("FREESHIP".equalsIgnoreCase(mode)) {
			f.setDiscountType("AMOUNT");
			f.setMaxDiscount(null);
		}
	}

	// ================= LIST =================

	@GetMapping("/index")
	public String index(@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "10") int size,
			@RequestParam(name = "q", required = false) String q,
			@RequestParam(name = "status", required = false) Integer status,
			@RequestParam(name = "discountType", required = false) String discountType,
			@RequestParam(name = "month", required = false) String month,
			@RequestParam(name = "shopId", required = false) Integer shopIdParam, HttpSession session, Model model) {

		Integer shopId = resolveShopId(shopIdParam, session);

		// ✅ Chỉ chặn khi user là SELLER thuần (không có ADMIN) mà thiếu shopId session
		if (!isAdmin(session) && isSeller(session) && (shopId == null || shopId <= 0)) {
			model.addAttribute("coupons", List.of());
			model.addAttribute("total", 0);
			model.addAttribute("errorMessage", "Không lấy được shopId trong session. Vui lòng đăng nhập lại.");
			model.addAttribute("shopId", null);
			return "admin/coupon/index";
		}

		model.addAttribute("coupons", service.adminList(page, size, q, status, discountType, month, shopId));
		model.addAttribute("total", service.adminCount(q, status, discountType, month, shopId));

		model.addAttribute("page", page);
		model.addAttribute("size", size);

		model.addAttribute("q", q == null ? "" : q);
		model.addAttribute("status", status);
		model.addAttribute("discountType", discountType == null ? "" : discountType.trim().toUpperCase());
		model.addAttribute("month", month == null ? "" : month.trim());
		model.addAttribute("shopId", shopId); // null => sàn, != null => shop

		return "admin/coupon/index";
	}

	// ================= CREATE =================

	@GetMapping("/create")
	public String create(@RequestParam(name = "mode", defaultValue = "PLATFORM") String mode,
			@RequestParam(name = "shopId", required = false) Integer shopIdParam, HttpSession session, Model model) {

		Integer shopId = resolveShopId(shopIdParam, session);

		// ✅ Chỉ chặn khi SELLER thuần mà không có shopId
		if (!isAdmin(session) && isSeller(session) && (shopId == null || shopId <= 0)) {
			model.addAttribute("errorMessage", "Không lấy được shopId trong session. Vui lòng đăng nhập lại.");
			return "admin/coupon/create";
		}

		// Có shopId => SHOP, không có => PLATFORM/FREESHIP
		String resolvedMode = (shopId != null) ? "SHOP" : mode.trim().toUpperCase();

		CouponForm f = new CouponForm();
		f.setStatus(1);
		f.setCouponType(resolvedMode);

		model.addAttribute("form", f);
		model.addAttribute("mode", resolvedMode);
		model.addAttribute("shopId", shopId);

		return "admin/coupon/create";
	}

	@PostMapping("/create")
	public String doCreate(@RequestParam(name = "mode", defaultValue = "PLATFORM") String mode,
			@RequestParam(name = "shopId", required = false) Integer shopIdParam,
			@Valid @ModelAttribute("form") CouponForm f, BindingResult br, HttpSession session, Model model) {

		Integer shopId = resolveShopId(shopIdParam, session);

		// ✅ Chỉ chặn khi SELLER thuần mà không có shopId
		if (!isAdmin(session) && isSeller(session) && (shopId == null || shopId <= 0)) {
			br.reject("err", "Không lấy được shopId trong session. Vui lòng đăng nhập lại.");
		}

		String resolvedMode = (shopId != null) ? "SHOP" : mode.trim().toUpperCase();

		if (br.hasErrors()) {
			model.addAttribute("mode", resolvedMode);
			model.addAttribute("shopId", shopId);
			return "admin/coupon/create";
		}

		try {
			CouponType type = ("FREESHIP".equals(resolvedMode)) ? CouponType.FREESHIP
					: ("SHOP".equals(resolvedMode)) ? CouponType.SHOP : CouponType.PLATFORM;

			service.adminCreate(f, type, shopId);
			return "redirect:/admin/coupons/index";
		} catch (Exception ex) {
			br.rejectValue("code", "err", ex.getMessage());
			model.addAttribute("mode", resolvedMode);
			model.addAttribute("shopId", shopId);
			return "admin/coupon/create";
		}
	}

	// ================= EDIT =================

	@GetMapping("/{id}/edit")
	public String edit(@PathVariable("id") int id, @RequestParam(name = "mode", required = false) String mode,
			Model model) {

		Coupon c = service.findById(id).orElseThrow(() -> new RuntimeException("Coupon not found"));

		// admin không sửa SHOP coupon
		if (c.getShopID() != null) {
			throw new RuntimeException("Không thể sửa coupon SHOP trong luồng admin");
		}

		CouponForm f = new CouponForm();
		f.setCouponID(c.getCouponId());
		f.setCode(c.getCode());
		f.setCouponType(c.getCouponType() != null ? c.getCouponType().name() : "PLATFORM");
		f.setDiscountType(c.getDiscountType());
		f.setDiscountValue(c.getDiscountValue());
		f.setMaxDiscount(c.getMaxDiscount());
		f.setMinOrderAmount(c.getMinOrderAmount());
		f.setStartDate(c.getStartDate());
		f.setEndDate(c.getEndDate());
		f.setUsageLimit(c.getUsageLimit());
		f.setStatus(c.getStatus());

		// Decide mode for UI:
		// - if user clicks toggle => use requestParam mode
		// - else use couponType from DB
		String resolvedMode = (mode != null) ? normMode(mode) : normMode(f.getCouponType());

		applyEditModeRules(f, resolvedMode);

		model.addAttribute("form", f);
		model.addAttribute("mode", resolvedMode);
		return "admin/coupon/edit";
	}

	@PostMapping("/{id}/edit")
	public String doEdit(@PathVariable("id") int id, @RequestParam(name = "mode", required = false) String mode,
			@Valid @ModelAttribute("form") CouponForm f, BindingResult br, Model model) {

		String resolvedMode = normMode(mode);

		// keep UI mode + enforce rules before validate display
		applyEditModeRules(f, resolvedMode);

		if (br.hasErrors()) {
			model.addAttribute("mode", resolvedMode);
			return "admin/coupon/edit";
		}

		try {
			service.adminUpdate(id, f);
			return "redirect:/admin/coupons/index";
		} catch (Exception ex) {
			br.rejectValue("code", "err", ex.getMessage());
			model.addAttribute("mode", resolvedMode);
			return "admin/coupon/edit";
		}
	}

	// ================= DELETE =================

	@PostMapping("/{id}/delete")
	public String delete(@PathVariable("id") int id) {
		service.adminDelete(id);
		return "redirect:/admin/coupons/index";
	}
}
