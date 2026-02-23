package projectSem4.com.controller.webController.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.annotation.JsonAlias;

import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.FlashSale;
import projectSem4.com.model.entities.FlashSaleItem;
import projectSem4.com.model.utils.DeviceType;
import projectSem4.com.service.admin.*;
import projectSem4.com.service.client.WishlistItemService;

// ✅ NEW: import service/repo sold
import projectSem4.com.model.repositories.InventoryLogRepository;
// hoặc nếu bạn muốn dùng InventoryService thì inject InventoryService cũng ok

import java.time.YearMonth;
import java.util.*;

@Controller
@RequestMapping("/admin/product")
public class ProductController {

	@Autowired
	private ProductService productService;
	@Autowired
	private ProductIamgeService productIamgeService;
	@Autowired
	private ShopService shopService;
	@Autowired
	private FlashSaleService flashSaleService;
	@Autowired
	private FlashSaleItemService flashSaleItemService;
	@Autowired
	private WishlistItemService wishlistItemService;
	@Autowired
	private BuyerNotificationService buyerNotificationService;

	// ✅ NEW: để lấy sold theo VariantID
	@Autowired
	private InventoryLogRepository inventoryLogRepository;

	// ---------- helpers ----------
	private Integer getSessionShopId(HttpServletRequest req) {
		var s = req.getSession(false);
		if (s == null)
			return null;

		Object v = s.getAttribute("shopId");
		if (v == null)
			v = s.getAttribute("shopID");
		if (v == null)
			v = s.getAttribute("ShopId");
		if (v == null)
			v = s.getAttribute("SHOP_ID");
		if (v == null)
			return null;

		if (v instanceof Integer)
			return (Integer) v;
		if (v instanceof Long)
			return ((Long) v).intValue();
		if (v instanceof Number)
			return ((Number) v).intValue();

		String str = String.valueOf(v).trim();
		if (str.isBlank())
			return null;

		try {
			return Integer.parseInt(str);
		} catch (Exception e) {
			return null;
		}
	}

	private String getSessionShopName(HttpServletRequest req) {
		Object o = (req.getSession(false) != null ? req.getSession(false).getAttribute("shopName") : null);
		return (o != null) ? String.valueOf(o) : null;
	}

	// ---------- device flags ----------
	@ModelAttribute
	public void injectDeviceFlags(Model model, HttpServletRequest req) {
		Object dt = req.getAttribute("deviceType");
		Object m = req.getAttribute("isMobile");
		Object t = req.getAttribute("isTablet");
		Object d = req.getAttribute("isDesktop");

		DeviceType deviceType = (dt instanceof DeviceType) ? (DeviceType) dt : DeviceType.DESKTOP;
		boolean isMobile = (m instanceof Boolean) && ((Boolean) m);
		boolean isTablet = (t instanceof Boolean) && ((Boolean) t);
		boolean isDesktop = (d instanceof Boolean) ? (Boolean) d : !isMobile && !isTablet;

		model.addAttribute("deviceType", deviceType);
		model.addAttribute("isMobile", isMobile);
		model.addAttribute("isTablet", isTablet);
		model.addAttribute("isDesktop", isDesktop);
	}

	private boolean reqIsMobile(HttpServletRequest req) {
		Object m = req.getAttribute("isMobile");
		return (m instanceof Boolean) && ((Boolean) m);
	}

	// ===== ROLE UTILS =====
	@SuppressWarnings("unchecked")
	private boolean hasRole(HttpServletRequest req, String r) {
		Object o = (req.getSession(false) != null) ? req.getSession(false).getAttribute("roles") : null;
		if (o instanceof List<?>) {
			for (Object it : (List<?>) o) {
				if (it != null && String.valueOf(it).toUpperCase().contains(r))
					return true;
			}
		}
		Object one = (req.getSession(false) != null) ? req.getSession(false).getAttribute("role") : null;
		return (one != null && String.valueOf(one).toUpperCase().contains(r));
	}

	private boolean canAccess(HttpServletRequest req) {
		return hasRole(req, "ADMIN") || hasRole(req, "SELLER");
	}

	private boolean canViewDetail(HttpServletRequest req, Integer productId) {
		Integer sid = getSessionShopId(req);
		return sid != null && sid > 0 && productService.belongsToShop(productId, sid);
		}

	private boolean canWriteProduct(HttpServletRequest req, Integer productId) {
		return canViewDetail(req, productId);
	}

	private Map<String, Object> denyDetailResponse() {
		return Map.of("ok", false, "message", "Bạn không có quyền xem chi tiết sản phẩm này.");
	}

	private Map<String, Object> denyWriteResponse() {
		return Map.of("ok", false, "message", "Bạn không có quyền thao tác.");
	}

	// =========================================================
	// ============== LIST/INDEX (API list) =====================
	// =========================================================
	@GetMapping("/list")
	@ResponseBody
	public List<Product> getAllProducts(@RequestParam(value = "shopId", required = false) Integer ignoredShopIdParam,
			HttpServletRequest req) {

		if (!canAccess(req))
			return List.of();

			Integer sessionShopId = getSessionShopId(req);
			if (sessionShopId == null || sessionShopId <= 0)
				return List.of();
			return productService.findProductsByShopId(sessionShopId);
		}

	// =========================================================
	// ===================== INDEX PAGE =========================
	// =========================================================
	@GetMapping({ "", "/" })
	public String index(@RequestParam(value = "page", defaultValue = "1") int page,
			@RequestParam(value = "size", defaultValue = "10") int size,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "categoryId", required = false) Integer categoryId,
			@RequestParam(value = "status", required = false) String status,
			@RequestParam(value = "minPrice", required = false) Double minPrice,
			@RequestParam(value = "maxPrice", required = false) Double maxPrice,
			@RequestParam(value = "month", required = false) String monthStr,
			@RequestParam(value = "shopId", required = false) Integer ignoredShopIdParam, Model model,
			HttpServletRequest req) {

		if (!canAccess(req)) {
			model.addAttribute("products", List.of());
			model.addAttribute("categories", productService.getAllCategories());
			model.addAttribute("fsStatusMap", Map.of());
			model.addAttribute("canHardDeleteMap", Map.of());
			model.addAttribute("currentPage", 1);
			model.addAttribute("totalPages", 1);
			model.addAttribute("errorMessage", "Bạn không có quyền truy cập.");
			return "admin/product/listProduct";
		}

		Integer sessionShopId = getSessionShopId(req);
			if (sessionShopId == null || sessionShopId <= 0) {
				model.addAttribute("products", List.of());
				model.addAttribute("categories", productService.getAllCategories());
				model.addAttribute("fsStatusMap", Map.of());
			model.addAttribute("canHardDeleteMap", Map.of());
			model.addAttribute("currentPage", 1);
			model.addAttribute("totalPages", 1);
				model.addAttribute("errorMessage", "Không xác định được shopId trong session. Vui lòng đăng nhập lại.");
			return "admin/product/listProduct";
		}

		int currentPage = Math.max(1, page);
		int pageSize = Math.max(1, size);

		Integer month = null;
		if (monthStr != null && !monthStr.isBlank()) {
			try {
				month = YearMonth.parse(monthStr.trim()).getMonthValue();
			} catch (Exception ignored) {
				month = null;
			}
		}

		List<Product> products = productService.searchProductsForAdmin(sessionShopId, keyword, categoryId, status,
				minPrice, maxPrice, month, currentPage, pageSize);

		int totalItems = productService.countProductsForAdmin(sessionShopId, keyword, categoryId, status, minPrice,
				maxPrice, month);

		int totalPages = (int) Math.ceil(totalItems / (double) pageSize);
		if (totalPages <= 0)
			totalPages = 1;

		// FS status map
		Map<Integer, Integer> fsStatusMap = new HashMap<>();
		for (Product p : products) {
			try {
				List<FlashSaleItem> items = flashSaleService.findItemsByProductId(p.getProductId());
				if (items == null || items.isEmpty()) {
					fsStatusMap.put(p.getProductId(), null);
					continue;
				}
				boolean hasActive = items.stream().anyMatch(i -> i.getStatus() == null || i.getStatus() == 1);
				if (hasActive) {
					fsStatusMap.put(p.getProductId(), 1);
					continue;
				}
				boolean hasCanceled = items.stream().anyMatch(i -> i.getStatus() != null && i.getStatus() == 2);
				fsStatusMap.put(p.getProductId(), hasCanceled ? 2 : null);
			} catch (Exception ignored) {
				fsStatusMap.put(p.getProductId(), null);
			}
		}

		// canHardDelete map
		Map<Integer, Boolean> canHardDeleteMap = new LinkedHashMap<>();
		for (Product p : products) {
			boolean can = false;
			try {
				if (p.getStatus() != null && p.getStatus() == 0) {
					can = productService.canHardDeleteProduct(p.getProductId());
				}
			} catch (Exception ignored) {
				can = false;
			}
			canHardDeleteMap.put(p.getProductId(), can);
		}

		String shopName = getSessionShopName(req);
		if (shopName == null || shopName.isBlank()) {
			try {
				shopName = shopService.getShopNameById(sessionShopId);
			} catch (Exception ignored) {
			}
		}

		model.addAttribute("products", products);
		model.addAttribute("categories", productService.getAllCategories());
		model.addAttribute("fsStatusMap", fsStatusMap);
		model.addAttribute("canHardDeleteMap", canHardDeleteMap);

		model.addAttribute("keyword", keyword);
		model.addAttribute("categoryId", categoryId);
		model.addAttribute("status", status);
		model.addAttribute("minPrice", minPrice);
		model.addAttribute("maxPrice", maxPrice);
		model.addAttribute("month", monthStr);

		model.addAttribute("shopId", sessionShopId);
		model.addAttribute("shopIdFromSession", sessionShopId);
		model.addAttribute("shopName", (shopName != null && !shopName.isBlank()) ? shopName : "Shop");

		model.addAttribute("currentPage", currentPage);
		model.addAttribute("totalPages", totalPages);

		return "admin/product/listProduct";
	}

	// =========================================================
	// ===================== CREATE (FORM) =======================
	// =========================================================
	@GetMapping("/create")
	public String showCreateForm(Model model, HttpServletRequest req) {
		if (!canAccess(req))
			return "redirect:/admin/product/";

		Integer sid = getSessionShopId(req);

		Product p = model.containsAttribute("product") ? (Product) model.getAttribute("product") : new Product();
		p.setShopId(sid);

			String shopName = getSessionShopName(req);
		if ((shopName == null || shopName.isBlank()) && sid != null && sid > 0) {
				try {
				shopName = shopService.getShopNameById(sid);
				} catch (Exception ignored) {
				}
			}

		model.addAttribute("product", p);
			model.addAttribute("shopName", (shopName != null && !shopName.isBlank()) ? shopName : "Shop");
			model.addAttribute("shopIdFromSession", sid);

		model.addAttribute("categories", productService.getAllCategories());
		model.addAttribute("readOnly", reqIsMobile(req));
		return "admin/product/createProduct";
	}

	// =========================================================
	// ===================== CREATE JSON =========================
	// =========================================================
	@PostMapping(value = "/create-json", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> createProductJson(@RequestBody ProductService.ProductCreateRequest reqBody,
			HttpServletRequest httpReq) {

		if (!canAccess(httpReq))
			return Map.of("ok", false, "message", "Bạn không có quyền thao tác.");
		if (reqIsMobile(httpReq))
			return Map.of("ok", false, "message", "Bạn đang dùng giao diện mobile: chỉ xem.");

			Integer sid = getSessionShopId(httpReq);
			if (sid == null || sid <= 0)
				return Map.of("ok", false, "message", "Không xác định được shopId trong session.");

			reqBody.shopId = sid;
		Map<String, Object> res;
		if (Boolean.TRUE.equals(reqBody.variantEnabled)) {
			res = productService.createProductWithVariantsJson(reqBody);
		} else {
			res = productService.createProductJson(reqBody);
		}

		if (Boolean.TRUE.equals(res.get("ok"))) {
			try {
					Integer productId = (res.get("productId") instanceof Number)
							? ((Number) res.get("productId")).intValue()
							: null;

					String shopName = getSessionShopName(httpReq);
				if (shopName == null || shopName.isBlank()) {
						try {
						shopName = shopService.getShopNameById(sid);
						} catch (Exception ignored) {
						}
					}
					if (shopName == null || shopName.isBlank())
						shopName = "một cửa hàng yêu thích";

				List<Integer> followerIds = wishlistItemService.getFollowerUserIds(sid);
					if (!followerIds.isEmpty()) {
					buyerNotificationService.notifyNewProductFromShop(sid, shopName, productId, reqBody.productName,
							followerIds);
				}
			} catch (Exception e) {
				System.err.println("Gửi thông báo tạo sản phẩm mới lỗi: " + e.getMessage());
			}
		}

		return res;
	}

	// =========================================================
	// ===================== DELETE PRODUCT ======================
	// =========================================================
	@DeleteMapping(value = "/{productId}", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<Map<String, Object>> deleteProduct(@PathVariable("productId") Integer productId,
			HttpServletRequest req) {

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());

		try {
			Map<String, Object> res = productService.deleteProduct(productId);
			if (Boolean.TRUE.equals(res.get("ok")))
				return ResponseEntity.ok(res);
			return ResponseEntity.badRequest().body(res);
		} catch (Exception e) {
			return ResponseEntity.status(500).body(Map.of("ok", false, "message", "Lỗi hệ thống."));
		}
	}

	// =========================================================
	// ===================== UPLOAD COVER ========================
	// =========================================================
	@PostMapping(value = "/{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> uploadProductImage(@PathVariable("productId") Integer productId,
			@RequestParam("file") MultipartFile file, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng giao diện mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		return productService.uploadProductImage(productId, file);
	}

	// =========================================================
	// ===================== SINGLE VARIANT ======================
	// =========================================================
	@PostMapping(value = "/{productId}/variant", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> createSingleVariantForProduct(@PathVariable("productId") Integer productId,
			@RequestParam(value = "variantName", required = false) String variantName,
			@RequestParam(value = "sku", required = false) String sku,
			@RequestParam(value = "price", required = false) String priceStr,
			@RequestParam(value = "quantity", required = false) String qtyStr,
			@RequestParam(value = "file", required = false) MultipartFile variantImage,
			@RequestParam(value = "logType", required = false, defaultValue = "1") Integer logType,
			@RequestParam(value = "unitCost", required = false) String unitCostStr,
			@RequestParam(value = "refOrderId", required = false) Integer ignoredRefOrderId, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng giao diện mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		return productService.createSingleVariantForProduct(productId, variantName, sku, priceStr, qtyStr, variantImage,
				logType, unitCostStr, null);
	}

	@GetMapping("/{productId}/variants/add")
	public String showAddVariantsPage(@PathVariable("productId") Integer productId, Model model,
			HttpServletRequest req) {

		if (!canAccess(req) || !canViewDetail(req, productId)) {
			model.addAttribute("errorMessage", "Bạn không có quyền xem sản phẩm này.");
			return "admin/product/ProductDetail";
		}

		ProductService.ProductDetailResponse payload = productService.getProductDetail(productId);
		if (payload == null || !payload.ok) {
			model.addAttribute("errorMessage", "Không tìm thấy sản phẩm");
			return "admin/product/ProductDetail";
		}

		model.addAttribute("product", payload.product);
		model.addAttribute("variants", payload.variants);
		model.addAttribute("productOptionPairs", payload.productOptionPairs);
		model.addAttribute("readOnly", reqIsMobile(req));
		return "admin/product/addProductVariant";
	}

	@GetMapping("/{productId}/options/edit")
	public String showEditOptionsPage(@PathVariable("productId") Integer productId, Model model,
			HttpServletRequest req) {

		if (!canAccess(req) || !canViewDetail(req, productId)) {
			model.addAttribute("errorMessage", "Bạn không có quyền xem sản phẩm này.");
			return "admin/product/ProductDetail";
		}

		ProductService.ProductDetailResponse payload = productService.getProductDetail(productId);
		if (payload == null || !payload.ok) {
			model.addAttribute("errorMessage", "Không tìm thấy sản phẩm");
			return "admin/product/ProductDetail";
		}

		model.addAttribute("product", payload.product);
		model.addAttribute("productOptionPairs", payload.productOptionPairs);
		model.addAttribute("readOnly", reqIsMobile(req));
		return "admin/product/editOptions";
	}

	@PostMapping(value = "/{productId}/options", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> updateProductOption(@PathVariable("productId") Integer productId,
			@RequestBody Map<String, Object> body, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		Object po = body.get("productOption");
		String productOption = (po != null) ? String.valueOf(po) : null;
		return productService.updateProductOption(productId, productOption);
	}

	@PostMapping(value = "/{productId}/variant-config", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> updateVariantConfig(@PathVariable("productId") Integer productId,
			@RequestBody Map<String, Object> cfg, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		return productService.updateVariantConfig(productId, cfg);
	}

	// =========================================================
	// ===================== DETAIL API ==========================
	// =========================================================
	@GetMapping("/{productId}")
	@ResponseBody
	public ResponseEntity<?> getProductDetail(@PathVariable("productId") Integer productId, HttpServletRequest req) {

		if (!canAccess(req) || !canViewDetail(req, productId)) {
			return ResponseEntity.status(403).body(denyDetailResponse());
		}

		ProductService.ProductDetailResponse payload = productService.getProductDetail(productId);
		if (!payload.ok)
			return ResponseEntity.status(404).body(Map.of("ok", false, "message", "Không tìm thấy sản phẩm"));
		return ResponseEntity.ok(payload);
	}

	// =========================================================
	// ===================== DETAIL PAGE =========================
	// =========================================================
	@GetMapping("/detail/{productId}")
	public String viewDetail(@PathVariable("productId") Integer productId, Model model, HttpServletRequest req) {

		if (!canAccess(req) || !canViewDetail(req, productId)) {
			model.addAttribute("errorMessage", "Bạn không có quyền xem sản phẩm này.");
			return "admin/product/detailProduct";
		}

		ProductService.ProductDetailResponse payload = productService.getProductDetail(productId);
		if (!payload.ok) {
			model.addAttribute("errorMessage", "Không tìm thấy sản phẩm");
			return "admin/product/detailProduct";
		}

		FlashSale currentFs = null;
		List<FlashSaleItem> fsItems = List.of();
		try {
			currentFs = flashSaleService.findCurrentByProductId(productId);
		} catch (Exception ignored) {
		}
		try {
			List<FlashSaleItem> tmp = flashSaleService.findItemsByProductId(productId);
			if (tmp != null)
				fsItems = tmp;
		} catch (Exception ignored) {
		}

		model.addAttribute("currentFlashSale", currentFs);
		model.addAttribute("flashSaleItems", fsItems);
		model.addAttribute("currentFlashSaleId", currentFs != null ? currentFs.getFlashSaleId() : null);

		model.addAttribute("product", payload.product);
		model.addAttribute("variants", payload.variants);
		model.addAttribute("productOptionPairs", payload.productOptionPairs);
		model.addAttribute("productImages", productIamgeService.findImagesForProduct(productId));
		model.addAttribute("readOnly", reqIsMobile(req));

		// ✅ NEW: soldMap cho view (nếu DTO chưa có sold)
		// payload.variants cần có variantId (nếu chưa có => bạn phải thêm variantId vào
		// DTO)
		Map<Long, Integer> soldMap = new HashMap<>();
		if (payload.variants != null) {
			for (Object obj : payload.variants) {
				// Nếu payload.variants là List<ProductVariantDTO> thì cast trực tiếp.
				// Mình viết "Object" để tránh lỗi compile nếu bạn đang dùng kiểu khác.
				try {
					// ✅ bạn sửa đúng type cho dự án bạn:
					projectSem4.com.dto.ProductVariantDTO v = (projectSem4.com.dto.ProductVariantDTO) obj;
					if (v != null && v.variantId != null) {
						int sold = inventoryLogRepository.getSoldQty(v.variantId);
						soldMap.put(v.variantId, sold);
					}
				} catch (Exception ignored) {
				}
			}
		}
		model.addAttribute("soldMap", soldMap);

		boolean canHardDelete = false;
		try {
			canHardDelete = !reqIsMobile(req) && canWriteProduct(req, productId)
					&& productService.canHardDeleteProduct(productId);
		} catch (Exception ignored) {
		}
		model.addAttribute("canHardDelete", canHardDelete);

		return "admin/product/ProductDetail";
	}

	// =========================================================
	// ===================== FLASH SALE ==========================
	// =========================================================
	@PostMapping(value = "/{productId}/flashsale/attach", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> attachToFlashSale(@PathVariable("productId") Integer productId,
			@RequestParam(value = "name", required = false) String name,
			@RequestParam(value = "start", required = false) String startStr,
			@RequestParam(value = "end", required = false) String endStr,
			@RequestParam(value = "quantity", required = false) Integer quantity,
			@RequestParam(value = "percent", required = false) Integer percent, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		if (quantity == null || quantity <= 0)
			return Map.of("ok", false, "message", "Số lượng khuyến mãi phải > 0.");
		if (percent == null || percent <= 0 || percent >= 100)
			return Map.of("ok", false, "message", "Phần trăm giảm giá phải trong (0, 100).");

		Integer shopId = getSessionShopId(req);
		String safeName = (name != null) ? name.trim() : null;

		return flashSaleService.attachProductToFlashSale(productId, shopId, safeName, startStr, endStr, quantity,
				percent);
	}

	@DeleteMapping(value = "/{productId}/flashsale", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<?> cancelFlashSaleByProduct(@PathVariable("productId") Integer productId,
			@RequestParam(value = "onlyActive", defaultValue = "false") boolean onlyActive, HttpServletRequest req) {

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());

		var res = flashSaleItemService.cancelAllByProductId(productId, onlyActive);
		if (Boolean.TRUE.equals(res.get("ok")))
			return ResponseEntity.ok(res);
		return ResponseEntity.badRequest().body(res);
	}

	@PostMapping(value = "/{productId}/flashsale", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<?> cancelFlashSaleByProductFallback(@PathVariable("productId") Integer productId,
			@RequestParam(value = "_method", required = false) String methodOverride,
			@RequestParam(value = "onlyActive", defaultValue = "false") boolean onlyActive, HttpServletRequest req) {

		if (!"delete".equalsIgnoreCase(methodOverride)) {
			return ResponseEntity.status(405).body(Map.of("ok", false, "message", "Method Not Allowed"));
		}

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());

		var res = flashSaleItemService.cancelAllByProductId(productId, onlyActive);
		if (Boolean.TRUE.equals(res.get("ok")))
			return ResponseEntity.ok(res);
		return ResponseEntity.badRequest().body(res);
	}

	// =========================================================
	// ===================== GALLERY =============================
	// =========================================================
	@PostMapping(value = "/{productId}/gallery", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> uploadGalleryImage(@PathVariable("productId") Integer productId,
			@RequestParam("file") MultipartFile file, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		return productIamgeService.uploadGalleryImage(productId, file);
	}

	@DeleteMapping(value = "/{productId}/gallery/{imageId}", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public Map<String, Object> deleteGalleryImage(@PathVariable("productId") Integer productId,
			@PathVariable("imageId") Integer imageId, HttpServletRequest req) {

		if (!canAccess(req))
			return denyWriteResponse();
		if (reqIsMobile(req))
			return Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem.");
		if (!canWriteProduct(req, productId))
			return denyWriteResponse();

		return productIamgeService.deleteGalleryImage(productId, imageId);
	}

	@GetMapping("/{productId}/gallery")
	@ResponseBody
	public Map<String, Object> listGallery(@PathVariable("productId") Integer productId, HttpServletRequest req) {

		if (!canAccess(req) || !canViewDetail(req, productId))
			return denyDetailResponse();
		return Map.of("ok", true, "items", productIamgeService.findImagesForProduct(productId));
	}

	// =========================================================
	// ============== API: PRODUCTS BY CATEGORY ==================
	// =========================================================
	@GetMapping(value = "/by-category/{categoryId}", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public List<Map<String, Object>> getProductsByCategory(@PathVariable("categoryId") Integer categoryId,
			@RequestParam(value = "shopId", required = false) Integer ignoredShopIdParam, HttpServletRequest req) {

		if (!canAccess(req))
			return List.of();

		Integer sid = getSessionShopId(req);
		if (sid == null || sid <= 0)
			return List.of();

		List<Product> products = productService.searchProductsForAdmin(sid, null, categoryId, null, null, null, null, 1,
				200);

		List<Map<String, Object>> result = new ArrayList<>();
		for (Product p : products) {
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("id", p.getProductId());
			m.put("name", p.getProductName());
			m.put("sku", null);
			m.put("price", null);
			m.put("status", p.getStatus());
			result.add(m);
		}
		return result;
	}

	// ===================== VARIANT: UPDATE / DELETE (INLINE)
	public static class VariantUpdateRequest {
		@JsonAlias({ "variantName", "varianName" })
		public String variantName;
		public String sku;
		public Double price;

		@JsonAlias({ "quantity", "stockQuantity" })
		public Integer quantity;

		public Boolean status;
	}

	@PutMapping(value = "/{productId}/variants/{variantId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<?> updateVariantInline(@PathVariable("productId") Integer productId,
			@PathVariable("variantId") Integer variantId, @RequestBody(required = false) VariantUpdateRequest body,
			HttpServletRequest req) {

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (body == null)
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Body rỗng."));

		Map<String, Object> res = productService.updateVariantInline(productId, variantId, body.variantName, body.sku,
				body.price, body.quantity, body.status);

		if (Boolean.TRUE.equals(res.get("ok")))
			return ResponseEntity.ok(res);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(res);
	}

	@DeleteMapping(value = "/{productId}/variants/{variantId}", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<?> deleteVariantInline(@PathVariable("productId") Integer productId,
			@PathVariable("variantId") Integer variantId, HttpServletRequest req) {

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());

		Map<String, Object> res = productService.deleteVariantInline(productId, variantId);

		if (Boolean.TRUE.equals(res.get("ok")))
			return ResponseEntity.ok(res);
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(res);
	}

	// =========================================================
	// ✅ UPDATE BASIC (AJAX)
	// =========================================================
	@PostMapping(value = "/{productId}/update-basic", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<Map<String, Object>> updateBasicProductAjax(@PathVariable("productId") Integer productId,
			@RequestParam("productName") String productName,
			@RequestParam(value = "mainImageFile", required = false) MultipartFile mainImageFile,
			HttpServletRequest req) {

		if (!canAccess(req))
			return ResponseEntity.status(403).body(denyWriteResponse());
		if (reqIsMobile(req))
			return ResponseEntity.badRequest().body(Map.of("ok", false, "message", "Bạn đang dùng mobile: chỉ xem."));
		if (!canWriteProduct(req, productId))
			return ResponseEntity.status(403).body(denyWriteResponse());

		String name = (productName == null) ? "" : productName.trim();
		if (name.isBlank()) {
			return ResponseEntity.badRequest()
					.body(Map.of("ok", false, "message", "Tên sản phẩm không được để trống."));
		}

		Map<String, Object> res = productService.updateBasic(productId, name, mainImageFile);
		boolean ok = Boolean.TRUE.equals(res.get("ok"));
		if (ok)
			return ResponseEntity.ok(res);

		String msg = String.valueOf(res.getOrDefault("message", "Cập nhật thất bại"));
		if (msg.toLowerCase().contains("đã tồn tại") || msg.toLowerCase().contains("trùng")) {
			return ResponseEntity.status(409).body(res);
		}
		return ResponseEntity.badRequest().body(res);
	}

	// =========================================================
	// ✅ UPDATE BASIC (PAGE SUBMIT)
	// =========================================================
	@PostMapping(value = "/{productId}/update-basic-page", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public String updateBasicProductPage(@PathVariable("productId") Integer productId,
			@RequestParam("productName") String productName,
			@RequestParam(value = "mainImageFile", required = false) MultipartFile mainImageFile,
			HttpServletRequest req) {

		if (!canAccess(req))
			return "redirect:/admin/product/";
		if (reqIsMobile(req))
			return "redirect:/admin/product/detail/" + productId;
		if (!canWriteProduct(req, productId))
			return "redirect:/admin/product/";

		productService.updateBasic(productId, productName, mainImageFile);
		return "redirect:/admin/product/detail/" + productId;
	}

	// =========================================================
	// ✅ HARD DELETE (LINK)
	// =========================================================
	@GetMapping("/{productId}/hard-delete")
	public String hardDeleteByLink(@PathVariable("productId") Integer productId, HttpServletRequest req) {

		if (!canAccess(req))
			return "redirect:/admin/product/";
		if (reqIsMobile(req))
			return "redirect:/admin/product/";
		if (!canWriteProduct(req, productId))
			return "redirect:/admin/product/";

		if (!productService.canHardDeleteProduct(productId))
			return "redirect:/admin/product/?error=hard_delete_blocked";

		try {
			productService.hardDeleteProduct(productId);
		} catch (Exception ignored) {
		}

		return "redirect:/admin/product/";
	}

	// ===================== ✅ CHECK INACTIVE =====================
	private boolean isInactive(Integer productId) {
		return productService.isInactive(productId);
	}
}
