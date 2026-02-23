package projectSem4.com.controller.webController.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import projectSem4.com.model.entities.Product;
import projectSem4.com.model.repositories.CategoryRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.service.admin.ProductService;
import projectSem4.com.service.client.SearchKeyService;
import projectSem4.com.service.admin.AnalyticsEventService;

import java.util.*;
import java.util.stream.Collectors;

@Controller
public class SearchController {

	@Autowired
	private ProductService productService;
	@Autowired
	private SearchKeyService searchKeyService;
	@Autowired
	private CategoryRepository categoryRepository;
	@Autowired
	private ShopRepository shopRepository;
	@Autowired
	private AnalyticsEventService analyticsEventService;

	private static final ObjectMapper MAPPER = new ObjectMapper();

	// ================= Helpers =================

	@SuppressWarnings("unchecked")
	private boolean hasRole(HttpSession session, String r) {
		if (session == null)
			return false;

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

	private Integer getSessionUserId(HttpSession session) {
		if (session == null)
			return null;
		Object uid = session.getAttribute("userId");
		if (uid == null)
			return null;
		if (uid instanceof Number)
			return ((Number) uid).intValue();
		try {
			return Integer.parseInt(String.valueOf(uid));
		} catch (Exception e) {
			return null;
		}
	}

	private Integer getSessionShopId(HttpSession session) {
		if (session == null)
			return null;
		Object s = session.getAttribute("shopId");
		if (s == null)
			return null;
		if (s instanceof Number)
			return ((Number) s).intValue();
		try {
			String str = String.valueOf(s).trim();
			if (str.isBlank())
				return null;
			return Integer.parseInt(str);
		} catch (Exception e) {
			return null;
		}
	}

	private Double parseDoubleSafe(String s) {
		if (s == null)
			return null;
		String t = s.trim();
		if (t.isEmpty())
			return null;
		try {
			return Double.valueOf(t);
		} catch (Exception e) {
			return null;
		}
	}

	// ================= SEARCH =================

	@GetMapping("/search")
	public String search(@RequestParam("keyword") String keyword,
			@RequestParam(value = "page", defaultValue = "1") Integer page,
			@RequestParam(value = "size", defaultValue = "12") Integer size,
			@RequestParam(value = "sortBy", required = false) String sortBy,

			// ✅ multi checkbox
			@RequestParam(value = "shopFilter", required = false) List<Integer> shopFilter,
			@RequestParam(value = "categoryFilter", required = false) List<Integer> categoryFilter,

			// ✅ read ALL params (multi)
			@RequestParam MultiValueMap<String, String> params,

			Model model, HttpServletRequest request) {

		if (keyword == null || keyword.isBlank())
			return "redirect:/home";
		final String kw = keyword.trim();

		// ===== Session =====
		HttpSession session = request.getSession(false);
		Integer userId = getSessionUserId(session);

		// ✅ If SELLER => exclude products of his/her own shop
		Integer sessionShopId = null;
		boolean isSeller = hasRole(session, "SELLER");
		if (isSeller) {
			sessionShopId = getSessionShopId(session);
		}

		// 1) Popular keyword count (guest also counts)
		try {
			searchKeyService.increaseSearchCount(kw);
		} catch (Exception ignore) {
		}

		// 2) Save recent search history (max 5)
		try {
			searchKeyService.saveRecentKeyword(userId, session, kw, 5);
		} catch (Exception ignore) {
		}

		// 3) Analytics (only when login)
		try {
			if (userId != null) {
				AnalyticsEventService.AnalyticsEventCreateRequest evt = new AnalyticsEventService.AnalyticsEventCreateRequest();
				evt.userId = userId;
				evt.eventType = "SEARCH";
				evt.searchKeyword = kw;
				evt.sessionId = (session != null ? session.getId() : null);
				evt.deviceInfo = request.getHeader("User-Agent");
				analyticsEventService.createEvent(evt);
			}
		} catch (Exception e) {
			System.err.println("Analytics log skipped: " + e.getMessage());
		}

		// 4) Search products
		List<Product> allResults = productService.searchProducts(null, kw, 200);

		// ✅ 4.1) Exclude seller's own products
		if (isSeller && sessionShopId != null && sessionShopId > 0) {
			final Integer myShopId = sessionShopId;
			allResults = allResults.stream().filter(p -> p.getShopId() == null || !p.getShopId().equals(myShopId))
					.collect(Collectors.toList());
		}

		// 5) Build priceMap once
		Map<Integer, Double> priceMapAll = productService.buildMinPriceMap(allResults);

		// 6) Build filterMap from productOption JSON
		Map<String, Set<String>> filterMap = new LinkedHashMap<>();
		for (Product p : allResults) {
			String opt = p.getProductOption();
			if (opt == null || opt.isBlank())
				continue;

			try {
				Map<String, Object> opts = MAPPER.readValue(opt, new TypeReference<Map<String, Object>>() {
				});
				for (Map.Entry<String, Object> e : opts.entrySet()) {
					String k = (e.getKey() == null) ? null : e.getKey().trim();
					if (k == null || k.isEmpty())
						continue;

					filterMap.putIfAbsent(k, new LinkedHashSet<>());
					Object v = e.getValue();

					if (v instanceof List<?>) {
						for (Object it : (List<?>) v) {
							if (it != null)
								filterMap.get(k).add(String.valueOf(it));
						}
					} else if (v != null) {
						filterMap.get(k).add(String.valueOf(v));
					}
				}
			} catch (Exception ex) {
				System.err.println("Parse option fail productId=" + p.getProductId() + ": " + ex.getMessage());
			}
		}

		// 7) Parse price range
		Double minPrice = parseDoubleSafe(params.getFirst("minPrice"));
		Double maxPrice = parseDoubleSafe(params.getFirst("maxPrice"));

		// 8) Filter (shop + category + price + opt_*)
		List<Product> filtered = allResults.stream().filter(p -> {

			// shop
			if (shopFilter != null && !shopFilter.isEmpty()) {
				Integer pShopId = p.getShopId();
				if (pShopId == null || !shopFilter.contains(pShopId))
					return false;
			}

			// category
			if (categoryFilter != null && !categoryFilter.isEmpty()) {
				Integer pCatId = p.getCategoryId();
				if (pCatId == null || !categoryFilter.contains(pCatId))
					return false;
			}

			// price (min variant price)
			Double price = priceMapAll.get(p.getProductId());
			if (minPrice != null && (price == null || price < minPrice))
				return false;
			if (maxPrice != null && (price == null || price > maxPrice))
				return false;

			// dynamic options (opt_*)
			try {
				// if user selected opt_* but product has no options -> exclude
				boolean hasOptParam = params.keySet().stream().anyMatch(k -> k != null && k.startsWith("opt_"));
				String optJson = p.getProductOption();

				if (hasOptParam && (optJson == null || optJson.isBlank()))
					return false;
				if (optJson == null || optJson.isBlank())
					return true;

				Map<String, Object> opts = MAPPER.readValue(optJson, new TypeReference<Map<String, Object>>() {
				});

				for (String paramKey : params.keySet()) {
					if (paramKey == null || !paramKey.startsWith("opt_"))
						continue;

					String optName = paramKey.substring(4); // remove opt_
					List<String> expectedValues = params.get(paramKey); // multi values

					if (expectedValues == null || expectedValues.isEmpty())
						continue;

					Object v = opts.get(optName);

					// OR within same group (choose any checked value)
					if (v instanceof List<?>) {
						boolean ok = expectedValues.stream().anyMatch(ev -> ((List<?>) v).contains(ev));
						if (!ok)
							return false;
					} else if (v != null) {
						if (!expectedValues.contains(String.valueOf(v)))
							return false;
					} else {
						return false;
					}
				}
			} catch (Exception ignore) {
				// if option JSON broken, you can decide exclude or keep.
				// safer: exclude when user filtering by opt_*
				boolean hasOptParam = params.keySet().stream().anyMatch(k -> k != null && k.startsWith("opt_"));
				if (hasOptParam)
					return false;
			}

			return true;
		}).collect(Collectors.toList());

		// 9) Sort
		if ("newest".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing(Product::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
		} else if ("priceAsc".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing(p -> priceMapAll.get(p.getProductId()),
					Comparator.nullsLast(Double::compareTo)));
		} else if ("priceDesc".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing((Product p) -> priceMapAll.get(p.getProductId()),
					Comparator.nullsLast(Double::compareTo)).reversed());
		}
		// bestseller/relevance: keep default order (as your current behavior)

		// 10) Paging
		int total = filtered.size();
		size = Math.max(1, Math.min(size, 60));
		int totalPages = Math.max(1, (int) Math.ceil(total / (double) size));
		page = Math.max(1, Math.min(page, totalPages));

		int from = (page - 1) * size;
		int to = Math.min(from + size, total);
		List<Product> paged = (from < to) ? filtered.subList(from, to) : List.of();

		// 11) priceMap for current page
		Map<Integer, Double> priceMap = new HashMap<>();
		for (Product p : paged) {
			priceMap.put(p.getProductId(), priceMapAll.get(p.getProductId()));
		}

		// ===== model =====
		model.addAttribute("keyword", kw);
		model.addAttribute("results", paged);
		model.addAttribute("priceMap", priceMap);

		model.addAttribute("filterMap", filterMap);
		model.addAttribute("shops", shopRepository.findAllShops());
		model.addAttribute("categories", categoryRepository.findAll());

		model.addAttribute("page", page);
		model.addAttribute("size", size);
		model.addAttribute("total", total);
		model.addAttribute("totalPages", totalPages);
		model.addAttribute("sortBy", sortBy);

		// ✅ selections for checked UI
		model.addAttribute("selectedShopFilter", shopFilter == null ? List.of() : shopFilter);
		model.addAttribute("selectedCategoryFilter", categoryFilter == null ? List.of() : categoryFilter);

		// optional debug
		model.addAttribute("isSeller", isSeller);
		model.addAttribute("sessionShopId", sessionShopId);

		return "client/search";
	}
}
