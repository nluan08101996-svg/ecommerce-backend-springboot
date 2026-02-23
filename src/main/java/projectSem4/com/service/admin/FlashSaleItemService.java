package projectSem4.com.service.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.FlashSaleItem;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.repositories.FlashSaleItemRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.model.utils.MyValidate;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class FlashSaleItemService {

	@Autowired
	private FlashSaleItemRepository flashSaleItemRepository;
	@Autowired
	private ProductRepository productRepository;
	@Autowired
	private ProductVariantRepository productVariantRepository;

	// =================== READ ===================

	public List<ItemDTO> findByFlashSaleId(int flashSaleId) {
		List<FlashSaleItem> items = flashSaleItemRepository.findByFlashSaleId(flashSaleId);
		return enrich(items);
	}

	public List<Integer> clientListActiveProductIds(int page, int size, String sortBy) {
		return flashSaleItemRepository.findActiveProductIdsPaged(page, size, sortBy);
	}

	public int clientCountActiveProductIds() {
		return flashSaleItemRepository.countActiveProductIds();
	}

	public PagedResult<ItemDTO> findPagedByFlashSaleId(int flashSaleId, int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);
		List<FlashSaleItem> rows = flashSaleItemRepository.findPagedByFlashSaleId(flashSaleId, p, s);
		int total = flashSaleItemRepository.countByFlashSaleId(flashSaleId);
		return new PagedResult<>(enrich(rows), total, p, s);
	}

	// =================== CREATE ===================

	public Map<String, Object> createOne(CreateRequest req) {
		Map<String, Object> res = new HashMap<>();

		MyValidate.SimpleErrors errs = validateCreate(req);
		if (errs.hasErrors()) {
			res.put("ok", false);
			res.put("message", errs.firstMessage());
			res.put("errors", errs.all());
			return res;
		}

		try {
			// ✅ IMPORTANT: exists only counts ACTIVE items (status null/1),
			// status=2 (canceled) items are allowed to be added again
			boolean exists = flashSaleItemRepository.existsActiveProductInFlashSale(req.flashSaleId, req.productId,
					null);
			if (exists) {
				res.put("ok", false);
				res.put("message", "The product already exists (active) in this Flash Sale.");
				return res;
			}

			FlashSaleItem it = new FlashSaleItem();
			it.setFlashSaleId(req.flashSaleId);
			it.setProductId(req.productId);
			it.setQuantity(req.quantity);
			it.setPercern(req.percern == null ? 0 : Math.max(0, req.percern));
			it.setTotalAmount(req.totalAmount == null ? 0f : Math.max(0f, req.totalAmount.floatValue()));

			// ✅ explicitly set active status for stable UI & queries
			it.setStatus(1);

			Integer id = flashSaleItemRepository.createReturningId(it);
			if (id == null) {
				res.put("ok", false);
				res.put("message", "Unable to retrieve FlashSaleItemID after creation.");
				return res;
			}

			res.put("ok", true);
			res.put("flashSaleItemId", id);
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error creating FlashSaleItem: " + e.getMessage());
			return res;
		}
	}

	@Transactional
	public Map<String, Object> bulkCreate(int flashSaleId, List<CreateRequest> requests) {
		Map<String, Object> res = new HashMap<>();
		if (requests == null || requests.isEmpty()) {
			res.put("ok", false);
			res.put("message", "Empty list.");
			return res;
		}

		for (CreateRequest r : requests) {
			r.flashSaleId = flashSaleId;
			MyValidate.SimpleErrors e = validateCreate(r);
			if (e.hasErrors()) {
				res.put("ok", false);
				res.put("message", "There is an invalid element: " + e.firstMessage());
				res.put("errors", e.all());
				return res;
			}
		}

		Set<Integer> seen = new HashSet<>();
		for (CreateRequest r : requests) {
			if (!seen.add(r.productId)) {
				res.put("ok", false);
				res.put("message", "The list contains duplicate productId: " + r.productId);
				return res;
			}
		}

		List<Integer> productIds = requests.stream().map(r -> r.productId).collect(Collectors.toList());

		// ✅ only check duplicates among ACTIVE items
		List<FlashSaleItem> existedActive = flashSaleItemRepository.findActiveByFlashSaleIdAndProductIds(flashSaleId,
				productIds);

		if (existedActive != null && !existedActive.isEmpty()) {
			res.put("ok", false);
			res.put("message", "Some products already exist (active) in this Flash Sale.");
			res.put("existedProductIds",
					existedActive.stream().map(FlashSaleItem::getProductId).collect(Collectors.toList()));
			return res;
		}

		List<FlashSaleItem> items = new ArrayList<>();
		for (CreateRequest r : requests) {
			FlashSaleItem it = new FlashSaleItem();
			it.setFlashSaleId(flashSaleId);
			it.setProductId(r.productId);
			it.setQuantity(r.quantity);
			it.setPercern(r.percern == null ? 0 : Math.max(0, r.percern));
			it.setTotalAmount(r.totalAmount == null ? 0f : Math.max(0f, r.totalAmount.floatValue()));
			it.setStatus(1); // ✅ active
			items.add(it);
		}

		try {
			int[][] result = flashSaleItemRepository.bulkCreate(items);
			int okCount = 0;
			if (result != null) {
				for (int[] arr : result) {
					for (int v : arr)
						if (v != java.sql.Statement.EXECUTE_FAILED)
							okCount++;
				}
			}
			boolean ok = okCount >= items.size();

			res.put("ok", ok);
			res.put("affected", okCount);
			if (!ok)
				res.put("message", "Not all expected rows were inserted.");
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Error bulk creating: " + e.getMessage());
			return res;
		}
	}

	// =================== UPDATE ===================

	public Map<String, Object> update(UpdateRequest req) {
		Map<String, Object> res = new HashMap<>();
		if (req.flashSaleItemId == null || req.flashSaleItemId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid FlashSaleItemID.");
			return res;
		}

		FlashSaleItem exist = flashSaleItemRepository.findById(req.flashSaleItemId);
		if (exist == null) {
			res.put("ok", false);
			res.put("message", "FlashSaleItem not found.");
			return res;
		}

		if (req.productId != null && req.productId <= 0) {
			res.put("ok", false);
			res.put("message", "Invalid ProductID.");
			return res;
		}
		if (req.quantity != null && req.quantity < 0) {
			res.put("ok", false);
			res.put("message", "Quantity must be >= 0.");
			return res;
		}
		if (req.percern != null && req.percern < 0) {
			res.put("ok", false);
			res.put("message", "Percern must be >= 0.");
			return res;
		}
		if (req.totalAmount != null && req.totalAmount < 0) {
			res.put("ok", false);
			res.put("message", "TotalAmount must be >= 0.");
			return res;
		}
		if (req.status != null && req.status != 1 && req.status != 2) {
			res.put("ok", false);
			res.put("message", "Status only accepts 1 (active) or 2 (canceled).");
			return res;
		}

		// ✅ if productId changes then check ACTIVE duplicates
		if (req.productId != null) {
			boolean dup = flashSaleItemRepository.existsActiveProductInFlashSale(exist.getFlashSaleId(), req.productId,
					exist.getFlashSaleItemId());
			if (dup) {
				res.put("ok", false);
				res.put("message", "The product already exists (active) in this Flash Sale.");
				return res;
			}
		}

		if (req.productId != null)
			exist.setProductId(req.productId);
		if (req.quantity != null)
			exist.setQuantity(req.quantity);
		if (req.percern != null)
			exist.setPercern(req.percern);
		if (req.totalAmount != null)
			exist.setTotalAmount(req.totalAmount.floatValue());
		if (req.status != null)
			exist.setStatus(req.status);

		String msg = flashSaleItemRepository.update(exist);
		boolean ok = msg != null && msg.toLowerCase(Locale.ROOT).contains("thành công");
		res.put("ok", ok);
		res.put("message", msg);
		res.put("flashSaleItemId", exist.getFlashSaleItemId());
		return res;
	}

	// =================== DELETE (hard delete, if still needed) ===================

	public Map<String, Object> delete(Integer flashSaleItemId) {
		Map<String, Object> res = new HashMap<>();
		if (flashSaleItemId == null || flashSaleItemId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid FlashSaleItemID.");
			return res;
		}
		String msg = flashSaleItemRepository.delete(flashSaleItemId);
		boolean ok = msg != null && msg.toLowerCase(Locale.ROOT).contains("thành công");
		res.put("ok", ok);
		res.put("message", msg);
		res.put("flashSaleItemId", flashSaleItemId);
		return res;
	}

	// =================== CANCEL (✅ update status=2) ===================

	/**
	 * CANCEL all FlashSaleItems of a product: - onlyActive=true: cancel only items
	 * belonging to an active FlashSale (by time) - onlyActive=false: cancel all
	 * items of the product (status null/1 -> 2)
	 */
	@Transactional
	public Map<String, Object> cancelAllByProductId(Integer productId, boolean onlyActive) {
		Map<String, Object> res = new HashMap<>();
		if (productId == null || productId <= 0) {
			res.put("ok", false);
			res.put("message", "Invalid productId.");
			return res;
		}

		int affected = onlyActive ? flashSaleItemRepository.markCanceledActiveByProductId(productId)
				: flashSaleItemRepository.markCanceledByProductId(productId);

		res.put("ok", true);
		res.put("canceled", affected);
		return res;
	}

	/**
	 * CANCEL by flashSaleId + productId (status null/1 -> 2)
	 */
	@Transactional
	public Map<String, Object> cancelByFlashSaleAndProduct(Integer flashSaleId, Integer productId) {
		Map<String, Object> res = new HashMap<>();
		if (flashSaleId == null || flashSaleId <= 0 || productId == null || productId <= 0) {
			res.put("ok", false);
			res.put("message", "Invalid flashSaleId/productId.");
			return res;
		}

		int affected = flashSaleItemRepository.markCanceledByFlashSaleIdAndProductId(flashSaleId, productId);
		res.put("ok", true);
		res.put("canceled", affected);
		return res;
	}

	// =================== BUSINESS HELPERS ===================

	public Map<String, Object> addRevenue(Integer flashSaleItemId, Double amount) {
		Map<String, Object> res = new HashMap<>();
		if (flashSaleItemId == null || flashSaleItemId <= 0) {
			res.put("ok", false);
			res.put("message", "Missing or invalid FlashSaleItemID.");
			return res;
		}
		if (amount == null || amount <= 0) {
			res.put("ok", false);
			res.put("message", "Amount must be > 0.");
			return res;
		}
		int rows = flashSaleItemRepository.addToTotalAmount(flashSaleItemId, amount);
		res.put("ok", rows > 0);
		res.put("affected", rows);
		return res;
	}

	// =================== VALIDATION & ENRICH ===================

	private MyValidate.SimpleErrors validateCreate(CreateRequest r) {
		MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();
		if (r.flashSaleId == null || r.flashSaleId <= 0)
			errs.add("flashSaleId", "Invalid FlashSaleID.");
		if (r.productId == null || r.productId <= 0)
			errs.add("productId", "Invalid ProductID.");
		if (r.quantity == null || r.quantity < 0)
			errs.add("quantity", "Quantity must be >= 0.");
		if (r.percern != null && r.percern < 0)
			errs.add("percern", "Percern must be >= 0.");
		if (r.totalAmount != null && r.totalAmount < 0)
			errs.add("totalAmount", "TotalAmount must be >= 0.");

		if (r.productId != null && r.productId > 0) {
			try {
				Product p = productRepository.findById(r.productId);
				if (p == null)
					errs.add("productId", "Product not found.");
			} catch (Exception ignored) {
				errs.add("productId", "Unable to validate Product.");
			}
		}
		return errs;
	}

	private List<ItemDTO> enrich(List<FlashSaleItem> items) {
		if (items == null || items.isEmpty())
			return Collections.emptyList();

		List<Integer> productIds = items.stream().map(FlashSaleItem::getProductId).distinct()
				.collect(Collectors.toList());

		Map<Integer, Product> productMap = new HashMap<>();
		for (Integer pid : productIds) {
			try {
				Product p = productRepository.findById(pid);
				if (p != null)
					productMap.put(pid, p);
			} catch (Exception ignored) {
			}
		}

		List<ItemDTO> out = new ArrayList<>(items.size());
		for (FlashSaleItem it : items) {
			Product p = productMap.get(it.getProductId());
			out.add(ItemDTO.from(it, p));
		}
		return out;
	}

	// =================== DTOs ===================

	public static class CreateRequest {
		public Integer flashSaleId;
		public Integer productId;
		public Integer quantity;
		public Integer percern;
		public Double totalAmount;
	}

	public static class UpdateRequest {
		public Integer flashSaleItemId;
		public Integer productId;
		public Integer quantity;
		public Integer percern;
		public Double totalAmount;
		public Integer status; // ✅ added to update status if needed
	}

	public static class ItemDTO {
		public Integer flashSaleItemId;
		public Integer flashSaleId;
		public Integer productId;
		public Integer quantity;
		public Integer percern;
		public Float totalAmount;
		public Integer status; // ✅ added

		public String productName;
		public String image;
		public Double basePrice;

		public static ItemDTO from(FlashSaleItem it, Product p) {
			ItemDTO d = new ItemDTO();
			d.flashSaleItemId = it.getFlashSaleItemId();
			d.flashSaleId = it.getFlashSaleId();
			d.productId = it.getProductId();
			d.quantity = it.getQuantity();
			d.percern = it.getPercern();
			d.totalAmount = it.getTotalAmount();
			d.status = it.getStatus();

			if (p != null) {
				d.productName = p.getProductName();
				d.image = p.getImage();
			}
			return d;
		}
	}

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

	// Helper to quickly create one item
	public Map<String, Object> createItem(Integer flashSaleId, Integer productId, Integer quantity, Integer percern) {
		CreateRequest r = new CreateRequest();
		r.flashSaleId = flashSaleId;
		r.productId = productId;
		r.quantity = quantity;
		r.percern = percern;
		return createOne(r);
	}

	// =================== (Flash sale DTO by product) ===================

	private Double getBasePriceFromVariants(Integer productId) {
		if (productId == null || productId <= 0)
			return null;
		try {
			var cheapest = productVariantRepository.findFirstByProductIdOrderByPriceAsc(productId);
			if (cheapest != null && cheapest.getPrice() != null)
				return cheapest.getPrice();
		} catch (Exception ignored) {
		}
		try {
			return productVariantRepository.getMinPriceOfProduct(productId.longValue());
		} catch (Exception ignored) {
		}
		return null;
	}

	public FlashSaleForProductDTO getActiveFlashSaleByProductId(Integer productId) {
		if (productId == null || productId <= 0)
			return null;

		// ✅ repo query should filter item.status null/1
		FlashSaleForProductDTO dto = flashSaleItemRepository.findActiveFlashSaleByProductId(productId);
		if (dto == null)
			return null;

		try {
			Double base = getBasePriceFromVariants(productId);
			if (base != null) {
				dto.setBasePrice(base);
				if (dto.getPercern() != null && dto.getPercern() > 0) {
					double sale = Math.max(0d, base * (100 - dto.getPercern()) / 100.0);
					dto.setSalePrice(sale);
				}
			}
		} catch (Exception ignored) {
		}
		return dto;
	}

	public List<FlashSaleForProductDTO> getAllFlashSalesByProductId(Integer productId) {
		if (productId == null || productId <= 0)
			return List.of();

		// up to you: this list can include status=2, but typically we return all to
		// view history
		List<FlashSaleForProductDTO> list = flashSaleItemRepository.findAllFlashSalesByProductId(productId);

		try {
			Double base = getBasePriceFromVariants(productId);
			if (base != null) {
				for (FlashSaleForProductDTO dto : list) {
					dto.setBasePrice(base);
					if (dto.getPercern() != null && dto.getPercern() > 0) {
						dto.setSalePrice(Math.max(0d, base * (100 - dto.getPercern()) / 100.0));
					}
				}
			}
		} catch (Exception ignored) {
		}

		return list;
	}

	public Double getActiveSalePriceIfAny(Integer productId) {
		FlashSaleForProductDTO dto = getActiveFlashSaleByProductId(productId);
		return (dto != null) ? dto.getSalePrice() : null;
	}

	public boolean isProductInActiveFlashSale(Integer productId) {
		return getActiveFlashSaleByProductId(productId) != null;
	}

	// FlashSaleItemService.java

	public List<Integer> clientListProductIds(int page, int size, String sortBy, String status, String q) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);
		String st = (status == null || status.isBlank()) ? "ONGOING" : status.trim().toUpperCase(Locale.ROOT);
		String keyword = (q == null) ? null : q.trim();

		return flashSaleItemRepository.findProductIdsByStatusPaged(p, s, sortBy, st, keyword);
	}

	public int clientCountProductIds(String status, String q) {
		String st = (status == null || status.isBlank()) ? "ONGOING" : status.trim().toUpperCase(Locale.ROOT);
		String keyword = (q == null) ? null : q.trim();

		return flashSaleItemRepository.countProductIdsByStatus(st, keyword);
	}

	public List<Product> clientListActiveProducts(int page, int size, String sortBy) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);

		List<Integer> ids = flashSaleItemRepository.findActiveProductIdsPaged(p, s, sortBy);
		if (ids == null || ids.isEmpty())
			return Collections.emptyList();

		// Nếu ProductRepository của bạn có findByIds(...) thì dùng trực tiếp.
		// Nếu chưa có, bạn có thể loop findById như dưới (nhưng nên bổ sung query IN
		// cho tối ưu).
		List<Product> products = new ArrayList<>();
		for (Integer id : ids) {
			try {
				Product pr = productRepository.findById(id);
				if (pr != null)
					products.add(pr);
			} catch (Exception ignore) {
			}
		}

		// Giữ đúng thứ tự ids (vì findById loop đã giữ rồi). Nếu bạn dùng
		// findByIds(...) thì cần reorder theo ids.
		return products;
	}

	public Map<Integer, FlashSaleForProductDTO> getActiveFlashSaleMapByProductIds(Collection<Integer> productIds) {
		if (productIds == null || productIds.isEmpty())
			return Collections.emptyMap();

		Map<Integer, FlashSaleForProductDTO> out = new HashMap<>();

		// ✅ Nếu repo có query bulk thì dùng (khuyến nghị).
		// Nếu CHƯA có, tạm thời fallback gọi từng id (nhưng vẫn OK về logic).
		// ---- Fallback (simple) ----
		for (Integer pid : productIds) {
			try {
				FlashSaleForProductDTO dto = getActiveFlashSaleByProductId(pid);
				if (dto != null)
					out.put(pid, dto);
			} catch (Exception ignore) {
			}
		}

		return out;
	}

	public List<FlashSaleForProductDTO> getActiveFlashSalesByProductIds(Collection<Integer> productIds) {
		if (productIds == null || productIds.isEmpty())
			return List.of();

		List<FlashSaleForProductDTO> list = new ArrayList<>();
		for (Integer pid : productIds) {
			FlashSaleForProductDTO dto = getActiveFlashSaleByProductId(pid);
			if (dto != null)
				list.add(dto);
		}
		return list;
	}

}
