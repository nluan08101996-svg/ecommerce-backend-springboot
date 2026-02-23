package projectSem4.com.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import projectSem4.com.dto.CouponForm;
import projectSem4.com.model.entities.Coupon;
import projectSem4.com.model.enums.CouponEnums.CouponType;
import projectSem4.com.model.repositories.CouponRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class CouponService {

	private final CouponRepository repo;

	public CouponService(CouponRepository repo) {
		this.repo = repo;
	}

	/* ================== Helpers ================== */

	private static String normCode(String code) {
		if (code == null)
			return null;
		return code.trim().replaceAll("\\s+", "").toUpperCase();
	}

	private static boolean isBlank(String s) {
		return s == null || s.trim().isEmpty();
	}

	private static String normDiscountType(Object discountType) {
		if (discountType == null)
			return "";
		return String.valueOf(discountType).trim().toUpperCase();
	}

	private static boolean isPercent(String dt) {
		return "PERCENT".equalsIgnoreCase(dt);
	}

	private static boolean isAmount(String dt) {
		return "AMOUNT".equalsIgnoreCase(dt);
	}

	private static LocalDateTime[] parseMonthRange(String month) {
		if (month == null || month.isBlank())
			return null;
		try {
			YearMonth ym = YearMonth.parse(month.trim());
			LocalDate first = ym.atDay(1);
			LocalDate firstNext = ym.plusMonths(1).atDay(1);
			return new LocalDateTime[] { first.atStartOfDay(), firstNext.atStartOfDay() };
		} catch (Exception e) {
			return null;
		}
	}

	private static void validateBusiness(Coupon c, Integer mustShopIdOrNull) {
		if (c.getStartDate() == null || c.getEndDate() == null)
			throw new RuntimeException("Start and end dates are required");

		if (c.getEndDate().isBefore(c.getStartDate()))
			throw new RuntimeException("End date must be after start date");

		if (c.getCouponType() == null)
			throw new RuntimeException("Coupon type is required");

		if (c.getCouponType() == CouponType.SHOP) {
			if (c.getShopID() == null)
				throw new RuntimeException("SHOP coupon must have a ShopID");
			if (mustShopIdOrNull != null && !c.getShopID().equals(mustShopIdOrNull))
				throw new RuntimeException("Coupon does not belong to the current shop");
		} else {
			if (c.getShopID() != null)
				throw new RuntimeException("PLATFORM/FREESHIP coupon must not have ShopID");
		}

		if (c.getDiscountValue() == null || c.getDiscountValue().compareTo(BigDecimal.ZERO) < 0)
			throw new RuntimeException("Discount value must be >= 0");

		String dt = isBlank(c.getDiscountType()) ? "" : c.getDiscountType().trim().toUpperCase();

		if (c.getCouponType() == CouponType.FREESHIP) {
			if (!isAmount(dt))
				throw new RuntimeException("FREESHIP must use DiscountType = AMOUNT");
			if (c.getMaxDiscount() != null && c.getMaxDiscount().compareTo(BigDecimal.ZERO) > 0)
				throw new RuntimeException("FREESHIP does not support MaxDiscount");
		}

		if (isPercent(dt)) {
			if (c.getDiscountValue().compareTo(BigDecimal.ZERO) < 0
					|| c.getDiscountValue().compareTo(new BigDecimal("100")) > 0)
				throw new RuntimeException("Percent discount must be between 0 and 100");

			if (c.getMaxDiscount() != null && c.getMaxDiscount().compareTo(BigDecimal.ZERO) < 0)
				throw new RuntimeException("MaxDiscount must be >= 0");
		}

		if (isAmount(dt)) {
			if (c.getMaxDiscount() != null && c.getMaxDiscount().compareTo(BigDecimal.ZERO) < 0)
				throw new RuntimeException("MaxDiscount must be >= 0");
		}

		if (c.getMinOrderAmount() == null || c.getMinOrderAmount().compareTo(BigDecimal.ZERO) < 0)
			throw new RuntimeException("MinOrderAmount must be >= 0");

		if (c.getUsageLimit() == null || c.getUsageLimit() < 0)
			throw new RuntimeException("UsageLimit must be >= 0");

		if (c.getUsedCount() == null)
			c.setUsedCount(0);

		if (c.getUsedCount() < 0 || c.getUsedCount() > c.getUsageLimit())
			throw new RuntimeException("Invalid UsedCount");
	}

	/* ================== Mapping ================== */

	private static Coupon mapFromForm(CouponForm f, CouponType type, Integer shopIdOrNull) {

		Coupon c = new Coupon();
		c.setCode(normCode(f.getCode()));
		c.setCouponType(type);

		String dt = normDiscountType(f.getDiscountType());
		if (type == CouponType.FREESHIP)
			dt = "AMOUNT";

		c.setDiscountType(dt);
		c.setDiscountValue(f.getDiscountValue());

		if (type == CouponType.FREESHIP || isAmount(dt)) {
			c.setMaxDiscount(null);
		} else {
			c.setMaxDiscount(f.getMaxDiscount());
		}

		c.setMinOrderAmount(f.getMinOrderAmount());
		c.setStartDate(f.getStartDate());
		c.setEndDate(f.getEndDate());
		c.setUsageLimit(f.getUsageLimit());
		c.setUsedCount(0);
		c.setStatus(f.getStatus());

		if (type == CouponType.SHOP)
			c.setShopID(shopIdOrNull);
		else
			c.setShopID(null);

		return c;
	}

	/*
	 * ================== Admin List / Count (with shopId filter) ==================
	 */

	public List<Coupon> adminList(int page, int size, String q, Integer status, String discountType, String month,
			Integer shopId) {
		String keyword = (q == null) ? "" : q.trim();
		String dt = (discountType == null) ? "" : discountType.trim().toUpperCase();

		if (!dt.equals("PERCENT") && !dt.equals("AMOUNT"))
			dt = "";
		if (status != null && status != 0 && status != 1)
			status = null;

		LocalDateTime[] range = parseMonthRange(month);
		LocalDateTime from = (range == null) ? null : range[0];
		LocalDateTime to = (range == null) ? null : range[1];

		// shopId == null → platform, shopId != null → shop
		return repo.adminFind(page, size, keyword, status, dt, from, to, shopId);
	}

	public int adminCount(String q, Integer status, String discountType, String month, Integer shopId) {
		String keyword = (q == null) ? "" : q.trim();
		String dt = (discountType == null) ? "" : discountType.trim().toUpperCase();

		if (!dt.equals("PERCENT") && !dt.equals("AMOUNT"))
			dt = "";
		if (status != null && status != 0 && status != 1)
			status = null;

		LocalDateTime[] range = parseMonthRange(month);
		LocalDateTime from = (range == null) ? null : range[0];
		LocalDateTime to = (range == null) ? null : range[1];

		return repo.adminCount(keyword, status, dt, from, to, shopId);
	}

	// Backward compatibility
	public List<Coupon> adminList(int page, int size, String q, Integer status, String discountType, String month) {
		return adminList(page, size, q, status, discountType, month, null);
	}

	public int adminCount(String q, Integer status, String discountType, String month) {
		return adminCount(q, status, discountType, month, null);
	}

	/* ================== Create / Update / Delete ================== */

	@Transactional
	public void adminCreate(CouponForm form, CouponType type, Integer shopId) {

		if (shopId != null) {
			type = CouponType.SHOP;
		} else {
			if (type == null)
				type = CouponType.PLATFORM;
			if (type == CouponType.SHOP)
				throw new RuntimeException("Cannot create SHOP coupon without shopId");
		}

		Coupon c = mapFromForm(form, type, shopId);
		validateBusiness(c, (type == CouponType.SHOP) ? shopId : null);

		if (type == CouponType.SHOP) {
			if (repo.existsCodeInShop(c.getCode(), shopId))
				throw new RuntimeException("Coupon code already exists in your shop");
			repo.insertForShop(c);
		} else {
			if (repo.existsCodePlatform(c.getCode()))
				throw new RuntimeException("Coupon code already exists on platform");
			repo.insertPlatform(c);
		}
	}

	@Transactional
	public void adminCreate(CouponForm form, CouponType type) {
		adminCreate(form, type, null);
	}

	@Transactional
	public void adminCreate(CouponForm form) {
		adminCreate(form, CouponType.PLATFORM, null);
	}

	public Optional<Coupon> findById(int couponId) {
		return repo.findById(couponId);
	}

	@Transactional
	public void adminUpdate(int couponId, CouponForm form) {

		Coupon db = repo.findById(couponId).orElseThrow(() -> new RuntimeException("Coupon not found"));

		if (db.getShopID() != null || db.getCouponType() == CouponType.SHOP) {
			throw new RuntimeException("Cannot update SHOP coupon in admin flow");
		}

		CouponType type = db.getCouponType() == null ? CouponType.PLATFORM : db.getCouponType();

		Coupon c = mapFromForm(form, type, null);
		c.setCouponID(couponId);

		validateBusiness(c, null);
		repo.updatePlatform(c);
	}

	@Transactional
	public void adminDelete(int couponId) {
		int rows = repo.deletePlatform(couponId);
		if (rows == 0)
			throw new RuntimeException("Coupon not found or not PLATFORM/FREESHIP");
	}

	/* ================== Seller APIs ================== */

	public List<Coupon> shopList(int shopId, int page, int size, String q) {
		return repo.findAllByShop(shopId, page, size, q);
	}

	public int shopCount(int shopId, String q) {
		return repo.countByShop(shopId, q);
	}

	@Transactional
	public void shopCreate(int shopId, CouponForm form) {
		Coupon c = mapFromForm(form, CouponType.SHOP, shopId);
		validateBusiness(c, shopId);

		if (repo.existsCodeInShop(c.getCode(), shopId))
			throw new RuntimeException("Coupon code already exists in your shop");

		repo.insertForShop(c);
	}

	@Transactional
	public void shopUpdate(int shopId, int couponId, CouponForm form) {

		Coupon db = repo.findById(couponId).orElseThrow(() -> new RuntimeException("Coupon not found"));

		if (db.getShopID() == null || !db.getShopID().equals(shopId))
			throw new RuntimeException("Coupon does not belong to your shop");

		Coupon c = mapFromForm(form, CouponType.SHOP, shopId);
		c.setCouponID(couponId);

		validateBusiness(c, shopId);
		repo.updateForShop(c);
	}

	@Transactional
	public void shopDelete(int shopId, int couponId) {
		int rows = repo.deleteForShop(couponId, shopId);
		if (rows == 0)
			throw new RuntimeException("Coupon not found or not owned by your shop");
	}

	/* ================== Public ================== */

	public boolean isActiveNow(Coupon c) {
		if (c == null || c.getStatus() == null || c.getStatus() != 1)
			return false;

		LocalDateTime now = LocalDateTime.now();
		return (now.isEqual(c.getStartDate()) || now.isAfter(c.getStartDate()))
				&& (now.isBefore(c.getEndDate()) || now.isEqual(c.getEndDate()));
	}

	public List<Coupon> getAllUserUnusedByType(String couponType, Integer buyerId) {
		if (couponType == null || buyerId == null)
			return List.of();
		return repo.getAllUserUnusedByType(couponType, buyerId);
	}
	public List<Coupon> getAllUserUnusedByType(String couponType, Integer buyerId, Integer userId) {
		if(couponType == null || buyerId == null) {
			return List.of();
			}
		return repo.getAllUserUnusedByType(couponType, buyerId, userId);
	}
		public List<Coupon> getByType(String couponType, Integer shopId) {
			if (couponType == null || couponType.isBlank())
				return Collections.emptyList();

		CouponType type;
		try {
			type = CouponType.valueOf(couponType.trim().toUpperCase());
		} catch (IllegalArgumentException ex) {
			return Collections.emptyList();
		}

		if (type == CouponType.SHOP) {
			if (shopId == null || shopId <= 0)
				return Collections.emptyList();
			return repo.findByShopId(shopId);
		}

		if (type == CouponType.PLATFORM || type == CouponType.FREESHIP) {
			List<Coupon> list = repo.findAllPlatform(0, 1000, "", null, "", null, null);
			return list.stream().filter(c -> c.getCouponType() == type).filter(this::isActiveNow)
					.collect(Collectors.toList());
		}

		return Collections.emptyList();
	}

	public Coupon getById(Long id) {
		if (id == null)
			return null;
		return repo.findById(id.intValue()).orElse(null);
	}

	public List<Coupon> getByShop(int shopId) {
		if (shopId <= 0)
			return Collections.emptyList();
		return repo.findByShopId(shopId);
	}

	// trong CouponService
	public List<Coupon> getAllActiveShopCoupons() {
		return repo.findByType("SHOP"); // repo của bạn đã có sẵn method này
	}

}
