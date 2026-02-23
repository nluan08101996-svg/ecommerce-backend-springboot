package projectSem4.com.controller.apiController.client;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.repositories.CategoryRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.service.admin.AnalyticsEventService;
import projectSem4.com.service.admin.ProductService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.client.SearchKeyService;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;


@RestController
@RequestMapping("api/search")
public class SearchApiController {
	@Autowired
	private ProductService productService;
	@Autowired
	private SearchKeyService searchKeyService;
	@Autowired
	private CategoryRepository categoryRepository;
	@Autowired
	private ShopRepository shopRepository;
	@Autowired
	private ShopService shopSrevice;
	
	@Autowired
	private AnalyticsEventService analyticsEventService;

	private static final ObjectMapper MAPPER = new ObjectMapper();
	
	@GetMapping("/search")
	public ResponseEntity<?> search(@RequestParam(name = "keyword" ,required = false) String keyword,
			@RequestParam(name = "page", defaultValue = "1") Integer page,
			@RequestParam(name = "size", defaultValue = "12") Integer size,
			@RequestParam(name = "sortBy", required = false) String sortBy,
			@RequestParam(name = "userId", required = false) Integer userId,
			@RequestParam Map<String, String> params,
			Model model, HttpServletRequest request) {

		
		if (keyword == null || keyword.isBlank()) {
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("success", false));
		}

		final String kw = keyword.trim();

		HttpSession session = request.getSession(false);
		Integer sessionShopId = null;
		boolean isSeller = false;
		if(userId == null) {
			var shop = shopSrevice.findShopIdByOwnerUserId(userId);
			if(shop != null) {
				isSeller = true;
				sessionShopId = shop;
				session.setAttribute("shopId", sessionShopId);
			}
		}
		

		// 1) Popular keyword count (guest cũng tính)
		try {
			searchKeyService.increaseSearchCount(kw);
		} catch (Exception ignore) {
		}

		// 2) Save recent search history (max 5)
		try {
			searchKeyService.saveRecentKeyword(userId, session, kw, 5);
		} catch (Exception ignore) {
		}

		// 3) Analytics chỉ khi login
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

		// ✅ 4.1) LOẠI sản phẩm của chính shop (nếu user là SELLER)
		if (isSeller && sessionShopId != null && sessionShopId > 0) {
			final Integer myShopId = sessionShopId;
			allResults = allResults.stream().filter(p -> {
				Integer pShopId = getProductShopId(p);
				return pShopId == null || !pShopId.equals(myShopId);
			}).collect(Collectors.toList());
		}

		// 5) Build price map 1 lần
		Map<Integer, Double> priceMapAll = productService.buildMinPriceMap(allResults);

		// 6) build filterMap từ productOption
		Map<String, Set<String>> filterMap = new HashMap<>();
		for (Product p : allResults) {
			String opt = p.getProductOption();
			if (opt == null || opt.isBlank())
				continue;
			try {
				Map<String, Object> opts = MAPPER.readValue(opt, new TypeReference<Map<String, Object>>() {
				});
				for (Map.Entry<String, Object> e : opts.entrySet()) {
					filterMap.putIfAbsent(e.getKey(), new HashSet<>());
					Object v = e.getValue();
					if (v instanceof List<?>) {
						for (Object it : (List<?>) v)
							filterMap.get(e.getKey()).add(String.valueOf(it));
					} else if (v != null) {
						filterMap.get(e.getKey()).add(String.valueOf(v));
					}
				}
			} catch (Exception ex) {
				System.err.println("Parse option fail productId=" + p.getProductId() + ": " + ex.getMessage());
			}
		}

		// 7) filter theo khoảng giá + option
		Double minPrice = (params.containsKey("minPrice") && !params.get("minPrice").isBlank())
				? Double.valueOf(params.get("minPrice"))
				: null;

		Double maxPrice = (params.containsKey("maxPrice") && !params.get("maxPrice").isBlank())
				? Double.valueOf(params.get("maxPrice"))
				: null;

		List<Product> filtered = allResults.stream().filter(p -> {
			try {
				// price
				Double price = priceMapAll.get(p.getProductId());
				if (minPrice != null && (price == null || price < minPrice))
					return false;
				if (maxPrice != null && (price == null || price > maxPrice))
					return false;

				// options động
				if (p.getProductOption() != null && !p.getProductOption().isBlank()) {
					Map<String, Object> opts = MAPPER.readValue(p.getProductOption(),
							new TypeReference<Map<String, Object>>() {
							});
					for (String key : filterMap.keySet()) {
						String paramKey = "opt_" + key;
						if (params.containsKey(paramKey)) {
							String expected = params.get(paramKey);
							Object v = opts.get(key);
							if (v instanceof List<?>) {
								if (!((List<?>) v).contains(expected))
									return false;
							} else if (v != null) {
								if (!expected.equals(String.valueOf(v)))
									return false;
							}
						}
					}
				}
			} catch (Exception ignore) {
			}
			return true;
		}).collect(Collectors.toList());

		// 8) sort
		if ("newest".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing(Product::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
		} else if ("priceAsc".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing(p -> priceMapAll.get(p.getProductId()),
					Comparator.nullsLast(Double::compareTo)));
		} else if ("priceDesc".equalsIgnoreCase(sortBy)) {
			filtered.sort(Comparator.comparing((Product p) -> priceMapAll.get(p.getProductId()),
					Comparator.nullsLast(Double::compareTo)).reversed());
		}

		// 9) paging
		int total = filtered.size();
		size = Math.max(1, Math.min(size, 60));
		int totalPages = Math.max(1, (int) Math.ceil(total / (double) size));
		page = Math.max(1, Math.min(page, totalPages));

		int from = (page - 1) * size;
		int to = Math.min(from + size, total);
		List<Product> paged = (from < to) ? filtered.subList(from, to) : List.of();

		// 10) priceMap cho trang
		Map<Integer, Double> priceMap = new HashMap<>();
		for (Product p : paged) {
			priceMap.put(p.getProductId(), priceMapAll.get(p.getProductId()));
		}
		Map<String, Object> res = new HashMap<>();

		// 11) model
		res.put("keyword", kw);
		res.put("results", paged);
		res.put("priceMap", priceMap);
		res.put("filterMap", filterMap);
		res.put("categories", categoryRepository.findAll());

		res.put("page", page);
		res.put("size", size);
		res.put("total", total);
		res.put("totalPages", totalPages);
		res.put("sortBy", sortBy);

		// optional debug (nếu bạn muốn xem có loại đúng không)
		res.put("isSeller", isSeller);
		res.put("sessionShopId", sessionShopId);

		return ResponseEntity.status(HttpStatus.OK).body(Map.of("success", false, "data", res));
	}
	
	private Integer getProductShopId(Product p) {
		if (p == null)
			return null;
		try {
			// ưu tiên getShopId()
			var m = p.getClass().getMethod("getShopId");
			Object v = m.invoke(p);
			if (v == null)
				return null;
			if (v instanceof Number)
				return ((Number) v).intValue();
			return Integer.parseInt(String.valueOf(v));
		} catch (Exception ignore) {
		}

		try {
			// fallback getShopID()
			var m = p.getClass().getMethod("getShopID");
			Object v = m.invoke(p);
			if (v == null)
				return null;
			if (v instanceof Number)
				return ((Number) v).intValue();
			return Integer.parseInt(String.valueOf(v));
		} catch (Exception ignore) {
		}

		return null;
	}
}
