package projectSem4.com.service.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import projectSem4.com.model.entities.FlashSale;
import projectSem4.com.model.entities.FlashSaleItem;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.repositories.FlashSaleRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.model.utils.MyValidate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * FlashSale service – uses StartDate/EndDate. - CRUD + paginated search - Get
 * FlashSale/Items by productId (directly calls FlashSaleRepository) -
 * Attach/detach product to/from Flash Sale
 */
@Service
public class FlashSaleService {

	@Autowired
	private FlashSaleRepository flashSaleRepository;

	@Autowired
	private ShopRepository shopRepository;

	private static final String PLATFORM_SHOP_NAME = "Platform";

	// =================== READ ===================

	/** Get list of FlashSale + include shopName in DTO */
	public List<FlashSaleDTO> findAllWithShopName(boolean includeExpired) {
		List<FlashSale> list = includeExpired ? flashSaleRepository.findAllIncludingExpired()
				: flashSaleRepository.findAllVisible();

		Map<Integer, String> shopNameCache = buildShopNameCache();
		List<FlashSaleDTO> out = new ArrayList<>(list.size());

		for (FlashSale fs : list) {
			String shopName = (fs.getShopId() == null) ? PLATFORM_SHOP_NAME : shopNameCache.get(fs.getShopId());
			out.add(FlashSaleDTO.fromEntity(fs, shopName));
		}
		return out;
	}

	/**
	 * Backward compatible: if old controller calls without params, default hides
	 * expired
	 */
	public List<FlashSaleDTO> findAllWithShopName() {
		return findAllWithShopName(false);
	}

	public List<Shop> getAllShops() {
		return shopRepository.findAllShops();
	}

	// =================== CREATE ===================

	public Map<String, Object> createFlashSaleJson(FlashSaleCreateRequest req) {
		Map<String, Object> res = new HashMap<>();
		MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();

		// ✅ SHOPID: allow NULL, only validate when user provides it
		if (req.shopId != null && req.shopId <= 0) {
			errs.add("shopId", "Invalid shop.");
		}

		if (MyValidate.isBlank(req.name)) {
			errs.add("name", "Flash Sale name must not be empty.");
		} else if (req.name.trim().length() > 255) {
			errs.add("name", "Flash Sale name max length is 255 characters.");
		}

		if (req.startDate == null)
			errs.add("startDate", "Please select a start date.");
		if (req.endDate == null)
			errs.add("endDate", "Please select an end date.");

		// ✅ Validate dates: not in the past + end > start
		validateStartEndNotPastAndOrder(errs, req.startDate, req.endDate);

		if (errs.hasErrors()) {
			res.put("ok", false);
			res.put("message", errs.firstMessage());
			res.put("errors", errs.all());
			return res;
		}

		try {
			FlashSale fs = new FlashSale();

			// ✅ Allow NULL (FlashSale of the "Platform")
			fs.setShopId(req.shopId);

			fs.setName(req.name != null ? req.name.trim() : null);
			fs.setStartDate(req.startDate);
			fs.setEndDate(req.endDate);

			Integer id = flashSaleRepository.createReturningId(fs);
			if (id == null) {
				res.put("ok", false);
				res.put("message", "Could not get FlashSaleID after creation.");
				return res;
			}

			res.put("ok", true);
			res.put("flashSaleId", id);
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error creating Flash Sale: " + e.getMessage());
			return res;
		}
	}

	// =================== UPDATE ===================

	public Map<String, Object> updateFlashSaleJson(FlashSaleUpdateRequest req) {
		Map<String, Object> res = new HashMap<>();

		if (req.flashSaleId == null || req.flashSaleId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid FlashSaleID.");
			return res;
		}

		FlashSale exist = flashSaleRepository.findById(req.flashSaleId);
		if (exist == null) {
			res.put("ok", false);
			res.put("message", "Flash Sale not found.");
			return res;
		}

		MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();

		// shopId optional, but if provided it must be valid
		if (req.shopId != null && req.shopId <= 0)
			errs.add("shopId", "Invalid shop.");
		if (req.name != null && req.name.trim().length() > 255)
			errs.add("name", "Flash Sale name max length is 255 characters.");

		LocalDateTime newStart = (req.startDate != null) ? req.startDate : exist.getStartDate();
		LocalDateTime newEnd = (req.endDate != null) ? req.endDate : exist.getEndDate();

		if (newStart == null)
			errs.add("startDate", "Please select a start date.");
		if (newEnd == null)
			errs.add("endDate", "Please select an end date.");

		// ✅ Validate dates: not in the past + end > start
		validateStartEndNotPastAndOrder(errs, newStart, newEnd);

		if (errs.hasErrors()) {
			res.put("ok", false);
			res.put("message", errs.firstMessage());
			res.put("errors", errs.all());
			return res;
		}

		try {
			if (req.shopId != null)
				exist.setShopId(req.shopId);
			if (req.name != null)
				exist.setName(req.name.trim());
			if (req.startDate != null)
				exist.setStartDate(req.startDate);
			if (req.endDate != null)
				exist.setEndDate(req.endDate);

			String msg = flashSaleRepository.update(exist);
			boolean ok = msg != null && msg.toLowerCase(Locale.ROOT).contains("thành công");

			res.put("ok", ok);
			res.put("message", msg);
			res.put("flashSaleId", exist.getFlashSaleId());
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error updating Flash Sale: " + e.getMessage());
			return res;
		}
	}

	// =================== DELETE ===================

	public Map<String, Object> deleteFlashSale(Integer flashSaleId) {
		Map<String, Object> res = new HashMap<>();

		if (flashSaleId == null || flashSaleId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid FlashSaleID.");
			return res;
		}

		try {
			String msg = flashSaleRepository.delete(flashSaleId);
			boolean ok = msg != null && msg.toLowerCase(Locale.ROOT).contains("thành công");

			res.put("ok", ok);
			res.put("message", msg);
			res.put("flashSaleId", flashSaleId);
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error deleting Flash Sale: " + e.getMessage());
			return res;
		}
	}

	// =================== DETAIL ===================

	public FlashSaleDetailResponse getFlashSaleDetail(Integer flashSaleId) {
		if (flashSaleId == null || flashSaleId <= 0)
			return new FlashSaleDetailResponse(false, null, null);

		FlashSale fs = flashSaleRepository.findById(flashSaleId);
		if (fs == null)
			return new FlashSaleDetailResponse(false, null, null);

		// ✅ shopId null => "Platform"
		String shopName = (fs.getShopId() == null) ? PLATFORM_SHOP_NAME
				: shopRepository.getShopNameById(fs.getShopId());

		return new FlashSaleDetailResponse(true, fs, shopName);
	}

	// =================== SEARCH / PAGINATION ===================

	public PagedResult<FlashSaleDTO> search(String keyword, Integer shopId, int page, int size,
			boolean includeExpired) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);

		List<FlashSale> rows = includeExpired ? flashSaleRepository.searchIncludingExpired(keyword, shopId, p, s)
				: flashSaleRepository.searchVisible(keyword, shopId, p, s);

		int total = includeExpired ? flashSaleRepository.countSearchIncludingExpired(keyword, shopId)
				: flashSaleRepository.countSearchVisible(keyword, shopId);

		Map<Integer, String> shopNameCache = buildShopNameCache();
		List<FlashSaleDTO> dtos = new ArrayList<>(rows.size());

		for (FlashSale fs : rows) {
			String sname = (fs.getShopId() == null) ? PLATFORM_SHOP_NAME : shopNameCache.get(fs.getShopId());
			dtos.add(FlashSaleDTO.fromEntity(fs, sname));
		}
		return new PagedResult<>(dtos, total, p, s);
	}

	/**
	 * Backward compatible: if old code calls search without flag, default hides
	 * expired
	 */
	public PagedResult<FlashSaleDTO> search(String keyword, Integer shopId, int page, int size) {
		return search(keyword, shopId, page, size, false);
	}

	public PagedResult<FlashSaleDTO> findAllPaged(int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);

		List<FlashSale> rows = flashSaleRepository.findAllPaged(p, s);
		int total = flashSaleRepository.countAll();

		Map<Integer, String> shopNameCache = buildShopNameCache();
		List<FlashSaleDTO> dtos = new ArrayList<>(rows.size());

		for (FlashSale fs : rows) {
			String sname = (fs.getShopId() == null) ? PLATFORM_SHOP_NAME : shopNameCache.get(fs.getShopId());
			dtos.add(FlashSaleDTO.fromEntity(fs, sname));
		}

		return new PagedResult<>(dtos, total, p, s);
	}

	// =================== PRODUCT HELPERS (CALLS REPOSITORY) ===================

	public FlashSale findCurrentByProductId(Integer productId) {
		if (productId == null || productId <= 0)
			return null;
		return flashSaleRepository.findCurrentByProductId(productId);
	}

	public List<FlashSaleItem> findItemsByProductId(Integer productId) {
		if (productId == null || productId <= 0)
			return List.of();
		List<FlashSaleItem> items = flashSaleRepository.findItemsByProductId(productId);
		return (items != null) ? items : List.of();
	}

	// =================== ATTACH / DETACH ===================

	public Map<String, Object> attachProductToFlashSale(Integer productId, Integer shopId, String name, String startStr,
			String endStr, Integer quantity, Integer percent) {

		Map<String, Object> res = new HashMap<>();

		// validate
		if (productId == null || productId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid ProductID.");
			return res;
		}
		if (quantity == null || quantity <= 0) {
			res.put("ok", false);
			res.put("message", "Promotion quantity must be > 0.");
			return res;
		}
		if (percent == null || percent <= 0 || percent >= 100) {
			res.put("ok", false);
			res.put("message", "Discount percent must be in (0, 100).");
			return res;
		}

		boolean hasCreateInputs = (name != null && !name.trim().isEmpty()) && (startStr != null && !startStr.isBlank())
				&& (endStr != null && !endStr.isBlank());

		try {
			Integer flashSaleId;

			if (hasCreateInputs) {
				// ✅ shopId can be null (create platform flash sale), but if provided it must be
				// >0
				if (shopId != null && shopId <= 0) {
					res.put("ok", false);
					res.put("message", "Invalid ShopID.");
					return res;
				}

				LocalDateTime start = parseDateTimeFlexible(startStr);
				LocalDateTime end = parseDateTimeFlexible(endStr);

				// ✅ Validate dates: not in the past + end > start
				MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();
				validateStartEndNotPastAndOrder(errs, start, end);
				if (errs.hasErrors()) {
					res.put("ok", false);
					res.put("message", errs.firstMessage());
					res.put("errors", errs.all());
					return res;
				}

				FlashSale fs = new FlashSale();
				fs.setShopId(shopId); // null => "Platform"
				fs.setName(name.trim());
				fs.setStartDate(start);
				fs.setEndDate(end);

				flashSaleId = flashSaleRepository.createReturningId(fs);
				if (flashSaleId == null) {
					res.put("ok", false);
					res.put("message", "Failed to create a new Flash Sale.");
					return res;
				}
			} else {
				FlashSale current = flashSaleRepository.findCurrentByProductId(productId);
				if (current == null) {
					res.put("ok", false);
					res.put("message", "No current Flash Sale. Please provide name/start/end to create one.");
					return res;
				}
				flashSaleId = current.getFlashSaleId();
			}

			Integer flashSaleItemId = flashSaleRepository.upsertFlashSaleItem(flashSaleId, productId, quantity,
					percent);

			boolean ok = (flashSaleItemId != null && flashSaleItemId > 0);
			res.put("ok", ok);
			res.put("flashSaleId", flashSaleId);

			if (ok) {
				res.put("flashSaleItemId", flashSaleItemId);
				res.put("message", "Product has been attached to Flash Sale successfully.");
			} else {
				res.put("message", "Cannot create/update FlashSaleItem.");
			}
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Attach error: " + e.getMessage());
			return res;
		}
	}

	public Map<String, Object> detachProductFromFlashSale(Integer productId) {
		Map<String, Object> res = new HashMap<>();

		if (productId == null || productId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid ProductID.");
			return res;
		}

		try {
			List<FlashSaleItem> items = findItemsByProductId(productId);
			if (items.isEmpty()) {
				res.put("ok", false);
				res.put("message", "This product is not attached to any Flash Sale.");
				return res;
			}

			int count = 0;
			for (FlashSaleItem item : items) {
				boolean deleted = flashSaleRepository.deleteFlashSaleItemById(item.getFlashSaleItemId());
				if (deleted)
					count++;
			}

			res.put("ok", true);
			res.put("deleted", count);
			res.put("message", "Product has been detached from Flash Sale successfully (" + count + " record(s)).");
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error detaching product from Flash Sale: " + e.getMessage());
			return res;
		}
	}

	// =================== HELPERS ===================

	private Map<Integer, String> buildShopNameCache() {
		List<Shop> shops = shopRepository.findAllShops();
		Map<Integer, String> map = new HashMap<>();
		for (Shop s : shops) {
			map.put(s.getShopId(), s.getShopName());
		}
		return map;
	}

	private LocalDateTime truncateToMinute(LocalDateTime dt) {
		if (dt == null)
			return null;
		return dt.withSecond(0).withNano(0);
	}

	/**
	 * ✅ Validate: start/end must not be in the past, and end must be > start.
	 * (Compare by minute to avoid second/nano differences)
	 */
	private void validateStartEndNotPastAndOrder(MyValidate.SimpleErrors errs, LocalDateTime startRaw,
			LocalDateTime endRaw) {
		if (errs == null)
			return;

		LocalDateTime now = truncateToMinute(LocalDateTime.now());
		LocalDateTime start = truncateToMinute(startRaw);
		LocalDateTime end = truncateToMinute(endRaw);

		// If null then the required validations already added errors outside; here just
		// skip
		if (start != null && start.isBefore(now)) {
			errs.add("startDate", "StartDate must not be in the past.");
		}
		if (end != null && end.isBefore(now)) {
			errs.add("endDate", "EndDate must not be in the past.");
		}
		if (start != null && end != null && !end.isAfter(start)) {
			errs.add("dateRange", "EndDate must be after StartDate.");
		}
	}

	/** Flexible parsing for common formats with ISO fallback. */
	private LocalDateTime parseDateTimeFlexible(String raw) {
		if (raw == null)
			throw new DateTimeParseException("null", "", 0);

		// yyyy-MM-dd -> 00:00
		try {
			LocalDate d = LocalDate.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
			return d.atStartOfDay();
		} catch (DateTimeParseException ignore) {
		}

		// common HTML datetime-local formats & variants
		List<DateTimeFormatter> fmts = List.of(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"),
				DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
				DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));

		for (DateTimeFormatter f : fmts) {
			try {
				return LocalDateTime.parse(raw, f);
			} catch (DateTimeParseException ignore) {
			}
		}

		// fallback ISO_LOCAL_DATE_TIME
		return LocalDateTime.parse(raw);
	}

	// =================== DTOs ===================

	public static class FlashSaleCreateRequest {
		public Integer shopId;
		public String name;
		public LocalDateTime startDate;
		public LocalDateTime endDate;
	}

	public static class FlashSaleUpdateRequest {
		public Integer flashSaleId;
		public Integer shopId; // optional
		public String name; // optional
		public LocalDateTime startDate; // optional
		public LocalDateTime endDate; // optional
	}

	public static class FlashSaleDetailResponse {
		public boolean ok;
		public FlashSale flashSale;
		public String shopName;

		public FlashSaleDetailResponse() {
		}

		public FlashSaleDetailResponse(boolean ok, FlashSale flashSale, String shopName) {
			this.ok = ok;
			this.flashSale = flashSale;
			this.shopName = shopName;
		}
	}

	/** List DTO (includes shopName) */
	public static class FlashSaleDTO {
		public Integer flashSaleId;
		public Integer shopId;
		public String name;
		public LocalDateTime startDate;
		public LocalDateTime endDate;
		public String shopName;
		public Integer status;

		public static FlashSaleDTO fromEntity(FlashSale fs, String shopName) {
			FlashSaleDTO d = new FlashSaleDTO();
			d.flashSaleId = fs.getFlashSaleId();
			d.shopId = fs.getShopId();
			d.name = fs.getName();
			d.startDate = fs.getStartDate();
			d.endDate = fs.getEndDate();
			d.shopName = (shopName != null && !shopName.isBlank()) ? shopName : PLATFORM_SHOP_NAME;
			d.status = fs.getStatus();
			return d;
		}
	}

	/** Standard paged result */
	public static class PagedResult<T> {
		public List<T> data;
		public int total;
		public int page;
		public int size;

		public PagedResult() {
		}

		public PagedResult(List<T> data, int total, int page, int size) {
			this.data = data;
			this.total = total;
			this.page = page;
			this.size = size;
		}
	}

	public Map<String, Object> refreshExpiredStatusesNow() {
		Map<String, Object> r = new HashMap<>();
		try {
			int a = flashSaleRepository.markExpiredFlashSales();
			int b = flashSaleRepository.markExpiredItemsByParent();
			r.put("ok", true);
			r.put("expiredSalesUpdated", a);
			r.put("expiredItemsUpdated", b);
		} catch (Exception e) {
			r.put("ok", false);
			r.put("message", e.getMessage());
		}
		return r;
	}
}
