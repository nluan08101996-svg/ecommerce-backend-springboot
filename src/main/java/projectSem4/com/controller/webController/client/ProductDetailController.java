package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.dto.VariantGroup;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.ProductImage;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.model.repositories.ProductImageRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.client.HomeService;
import projectSem4.com.service.client.ReviewService;
import projectSem4.com.service.client.ShopFollowerService;

import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/productdetails")
public class ProductDetailController {
	@Autowired
	private HomeService homeService;
	@Autowired
	private ProductRepository productRepository;
	@Autowired
	private ProductVariantRepository productVariantRepository;
	@Autowired
	private ProductImageRepository productImageRepository;
	@Autowired
	private ReviewService reviewService;
	@Autowired
	private FlashSaleItemService flashSaleItemService;
	@Autowired
	private ShopService shopService;
	@Autowired
	private ShopFollowerService shopFollowerService;

	private static final long FOLLOW_COOLDOWN_MS = 3000; // 3s

	// =================== MAIN ===================

	@GetMapping("/{productId}")
	public String view(@PathVariable("productId") Integer productId, Model model, HttpSession session) {

		Product p = productRepository.findById(productId);
		if (p == null)
			return "redirect:/";

		List<ProductVariant> variants = productVariantRepository.findByProductId(productId.longValue());
		List<ProductImage> images = productImageRepository.findByProductId(productId);

		// ===================== FlashSale của product hiện tại =====================
		FlashSaleForProductDTO flashSale = null;
		try {
			flashSale = flashSaleItemService.getActiveFlashSaleByProductId(productId);
		} catch (Exception ignored) {
		}

		// =========================================================
		// Variant Groups (GIỮ NGUYÊN LOGIC CŨ)
		// =========================================================
		LinkedHashMap<String, String> keyNormToDisplayKey = new LinkedHashMap<>();
		LinkedHashMap<String, LinkedHashSet<String>> valuesByKeyNorm = new LinkedHashMap<>();
		Map<Long, List<Map.Entry<String, String>>> variantAttrs = new LinkedHashMap<>();

		for (ProductVariant v : variants) {
			String raw = v.getVarianName();
			if (raw == null || raw.isBlank())
				continue;

			Map<String, String> attrs = safeParseVariantName(raw);
			if (attrs.isEmpty())
				continue;

			variantAttrs.put(v.getVariantId(), attrs.entrySet().stream()
					.map(e -> new AbstractMap.SimpleEntry<>(e.getKey(), e.getValue())).collect(Collectors.toList()));

			for (Map.Entry<String, String> e : attrs.entrySet()) {
				String key = e.getKey().trim();
				String val = e.getValue().trim();
				if (key.isEmpty() || val.isEmpty())
					continue;

				String keyNorm = normalizeKey(key);
				keyNormToDisplayKey.putIfAbsent(keyNorm, key);
				valuesByKeyNorm.putIfAbsent(keyNorm, new LinkedHashSet<>());
				valuesByKeyNorm.get(keyNorm).add(val);
			}
		}

		List<VariantGroup> variantGroups = new ArrayList<>();
		for (Map.Entry<String, String> e : keyNormToDisplayKey.entrySet()) {
			variantGroups.add(new VariantGroup(e.getValue(), new ArrayList<>(valuesByKeyNorm.get(e.getKey()))));
		}

		// ===================== Reviews =====================
		Map<String, Object> rv = reviewService.getByProduct(productId, 1, 6);

		// ===================== Shop =====================
		ShopView shop = null;
		Integer productCount = null;
		try {
			shop = shopService.getShopById(p.getShopId());
			if (shop != null) {
				productCount = productRepository.countByShopId(shop.getShopId());
			}
		} catch (Exception ignored) {
		}

		// ===================== Follow state =====================
		Integer userId = getIntFromSession(session, "userId");
		boolean following = (userId != null && shop != null)
				&& shopFollowerService.isFollowing(shop.getShopId(), userId);
		int followers = (shop != null) ? shopFollowerService.countFollowers(shop.getShopId()) : 0;

		Integer sessionShopId = getIntFromSession(session, "shopId");
		boolean isOwnerShop = (shop != null && sessionShopId != null && sessionShopId.equals(shop.getShopId()));

		// =========================================================
		// ✅ RELATED PRODUCTS (đổ vào Featured section)
		// Ưu tiên cùng category -> bù thêm cùng shop (tối đa 8)
		// =========================================================
		final int LIMIT = 8;

		Integer shopId = p.getShopId();
		Integer categoryId = null;
		try {
			// ⚠️ đổi field này nếu entity Product bạn khác tên
			categoryId = p.getCategoryId();
		} catch (Exception ignored) {
		}

		List<Product> featuredProducts = new ArrayList<>();

		// 1) lấy theo category trong cùng shop
		try {
			if (shopId != null && categoryId != null) {
				// ⚠️ Bạn cần có method này trong ProductRepository
				featuredProducts.addAll(productRepository.findRelatedByCategory(categoryId, shopId, productId, LIMIT));
			}
		} catch (Exception ignored) {
		}

		// 2) bù thêm theo shop nếu chưa đủ

		// 3) loại trùng + null + loại product hiện tại
		featuredProducts = featuredProducts.stream()
				.filter(x -> x != null && x.getProductId() != null && !x.getProductId().equals(productId))
				.collect(Collectors.collectingAndThen(
						Collectors.toMap(Product::getProductId, x -> x, (a, b) -> a, LinkedHashMap::new),
						m -> new ArrayList<>(m.values())));

		// =========================================================
		// ✅ GIÁ + FLASHSALE GIỐNG HOME
		// =========================================================
		Map<Integer, Double> featuredPriceMap = homeService.buildMinPriceMap(featuredProducts, Collections.emptyList(),
				Collections.emptyList(), Collections.emptyList());

		Set<Integer> featuredIds = featuredProducts.stream().map(Product::getProductId).collect(Collectors.toSet());

		Map<Integer, FlashSaleForProductDTO> featuredFlashSaleMap = flashSaleItemService
				.getActiveFlashSaleMapByProductIds(featuredIds);

		if (featuredFlashSaleMap != null) {
			for (Map.Entry<Integer, FlashSaleForProductDTO> e : featuredFlashSaleMap.entrySet()) {
				FlashSaleForProductDTO dto = e.getValue();
				if (dto != null && dto.getSalePrice() != null) {
					featuredPriceMap.put(e.getKey(), dto.getSalePrice());
				}
			}
		}

		// ===================== Bind model =====================
		model.addAttribute("product", p);
		model.addAttribute("variants", variants);
		model.addAttribute("productImages", images);

		model.addAttribute("variantGroups", variantGroups);
		model.addAttribute("variantAttrs", variantAttrs);

		model.addAttribute("flashSale", flashSale);
		model.addAttribute("rvData", rv);

		model.addAttribute("shop", shop);
		model.addAttribute("shopProductCount", productCount);

		model.addAttribute("following", following);
		model.addAttribute("followers", followers);

		model.addAttribute("isOwnerShop", isOwnerShop);
		model.addAttribute("sessionShopId", sessionShopId);

		// FEATURED (thực chất là RELATED)
		model.addAttribute("featuredProducts", featuredProducts);
		model.addAttribute("featuredPriceMap", featuredPriceMap);
		model.addAttribute("featuredFlashSaleMap", featuredFlashSaleMap);

		return "client/product/details";
	}

	@GetMapping("")
	public String indexFallback() {
		return "redirect:/";
	}

	// =================== API: Reviews ===================

	@GetMapping("/{productId}/reviews")
	@ResponseBody
	public ResponseEntity<?> reviewsByProduct(@PathVariable("productId") Integer productId,
			@RequestParam(value = "page", defaultValue = "1") int page,
			@RequestParam(value = "size", defaultValue = "6") int size) {
		Map<String, Object> rv = reviewService.getByProduct(productId, page, size);
		return ResponseEntity.ok(rv);
	}

	// =================== FOLLOW (NORMAL REDIRECT) ===================

	@PostMapping("/{productId}/shop/follow")
	public String followShopFromProduct(@PathVariable("productId") Integer productId, HttpSession session,
			RedirectAttributes ra) {

		String spamMsg = checkCooldownMsg(session, "FOLLOW_" + productId, FOLLOW_COOLDOWN_MS);
		if (spamMsg != null) {
			ra.addFlashAttribute("toastType", "warning");
			ra.addFlashAttribute("toastMsg", spamMsg);
			return "redirect:/productdetails/" + productId;
		}

		Product p = productRepository.findById(productId);
		if (p == null)
			return "redirect:/";

		Integer userId = getIntFromSession(session, "userId");
		Map<String, Object> result = shopFollowerService.followShop(p.getShopId(), userId);

		ra.addFlashAttribute("toastType", Boolean.TRUE.equals(result.get("success")) ? "success" : "danger");
		ra.addFlashAttribute("toastMsg", String.valueOf(result.getOrDefault("message", "Không thể theo dõi shop.")));

		return "redirect:/productdetails/" + productId;
	}

	@PostMapping("/{productId}/shop/unfollow")
	public String unfollowShopFromProduct(@PathVariable("productId") Integer productId, HttpSession session,
			RedirectAttributes ra) {

		String spamMsg = checkCooldownMsg(session, "UNFOLLOW_" + productId, FOLLOW_COOLDOWN_MS);
		if (spamMsg != null) {
			ra.addFlashAttribute("toastType", "warning");
			ra.addFlashAttribute("toastMsg", spamMsg);
			return "redirect:/productdetails/" + productId;
		}

		Product p = productRepository.findById(productId);
		if (p == null)
			return "redirect:/";

		Integer userId = getIntFromSession(session, "userId");
		Map<String, Object> result = shopFollowerService.unfollowShop(p.getShopId(), userId);

		ra.addFlashAttribute("toastType", Boolean.TRUE.equals(result.get("success")) ? "success" : "danger");
		ra.addFlashAttribute("toastMsg", String.valueOf(result.getOrDefault("message", "Không thể bỏ theo dõi shop.")));

		return "redirect:/productdetails/" + productId;
	}

	// =================== Helpers ===================

	private static Integer getIntFromSession(HttpSession session, String key) {
		Object obj = session.getAttribute(key);
		if (obj == null)
			return null;
		if (obj instanceof Integer)
			return (Integer) obj;
		if (obj instanceof Long)
			return ((Long) obj).intValue();
		if (obj instanceof String) {
			try {
				return Integer.parseInt((String) obj);
			} catch (Exception ignored) {
			}
		}
		return null;
	}

	private static String normalizeKey(String s) {
		if (s == null)
			return "";
		String t = s.trim().toLowerCase(Locale.ROOT);
		t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
		t = t.replaceAll("\\s+", "");
		return t;
	}

	private Map<String, String> safeParseVariantName(String raw) {
		LinkedHashMap<String, String> manual = new LinkedHashMap<>();
		if (raw == null)
			return manual;

		String[] parts = raw.split("\\s*[|;/,]\\s*");
		for (String part : parts) {
			if (part == null || part.isBlank())
				continue;
			String[] kv = part.split("\\s*[:=]\\s*", 2);
			String k = kv[0] != null ? kv[0].trim() : "";
			String v = (kv.length > 1 && kv[1] != null) ? kv[1].trim() : "";

			if (!k.isEmpty())
				manual.put(k, v);
		}
		return manual;
	}

	private String checkCooldownMsg(HttpSession session, String keySuffix, long cooldownMs) {
		String key = "COOLDOWN_" + keySuffix;

		Long last = (Long) session.getAttribute(key);
		long now = System.currentTimeMillis();

		if (last != null) {
			long diff = now - last;
			if (diff < cooldownMs) {
				long retryAfter = cooldownMs - diff;
				double sec = Math.ceil(retryAfter / 1000.0);
				return "Bạn thao tác quá nhanh. Vui lòng thử lại sau " + (int) sec + "s.";
			}
		}

		session.setAttribute(key, now);
		return null;
	}
}
