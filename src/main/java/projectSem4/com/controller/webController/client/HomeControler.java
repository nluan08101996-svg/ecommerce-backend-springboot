package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.Category;
import projectSem4.com.model.entities.Product;
import projectSem4.com.service.admin.CategoryService;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.client.HomeService;
import projectSem4.com.service.client.SearchKeyService;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("home")
public class HomeControler {

	@Autowired
	private HomeService homeService;

	@Autowired
	private CategoryService categoryService;

	@Autowired
	private SearchKeyService searchKeyService;

	@Autowired
	private FlashSaleItemService flashSaleItemService;

	@GetMapping("")
	public String index(Model model, HttpServletRequest req) {

		// ✅ login state
		boolean isLoggedIn = isLoggedIn(req);
		model.addAttribute("isLoggedIn", isLoggedIn);

		int limitTab = isLoggedIn ? 12 : 9;
		int limitSuggestions = isLoggedIn ? 24 : 9;

		// ✅ shopId of logged-in seller (if any) -> hide their own products on client
		Integer loggedInShopId = getLoggedInShopId(req);

		// ===================== PRODUCTS =====================
		List<Product> arrivals = homeService.getLatest(limitTab);
		List<Product> bestSellers = homeService.getBestSellers(limitTab);

		// On Sale: products in ACTIVE Flash Sales
		List<Product> onSale = flashSaleItemService.clientListActiveProducts(1, limitTab, "NEWEST");

		List<Product> suggestions = homeService.getLatest(limitSuggestions);

		// ✅ FILTER: hide products belonging to loggedInShopId
		arrivals = excludeShopProducts(arrivals, loggedInShopId);
		bestSellers = excludeShopProducts(bestSellers, loggedInShopId);
		onSale = excludeShopProducts(onSale, loggedInShopId);
		suggestions = excludeShopProducts(suggestions, loggedInShopId);

		// price map (min/base price)
		Map<Integer, Double> priceMap = homeService.buildMinPriceMap(arrivals, bestSellers, onSale, suggestions);

		// collect all product ids (distinct)
		Set<Integer> allProductIds = new HashSet<>();
		addAllIds(allProductIds, arrivals);
		addAllIds(allProductIds, bestSellers);
		addAllIds(allProductIds, onSale);
		addAllIds(allProductIds, suggestions);

		// flashSaleMap in ONE call (avoid N+1)
		Map<Integer, FlashSaleForProductDTO> flashSaleMap = flashSaleItemService
				.getActiveFlashSaleMapByProductIds(allProductIds);

		// override displayed price with salePrice (if any)
		if (flashSaleMap != null && !flashSaleMap.isEmpty()) {
			for (Map.Entry<Integer, FlashSaleForProductDTO> e : flashSaleMap.entrySet()) {
				Integer pid = e.getKey();
				FlashSaleForProductDTO dto = e.getValue();
				if (dto != null && dto.getSalePrice() != null) {
					priceMap.put(pid, dto.getSalePrice());
				}
			}
		}

		// root categories
		List<Category> rootCategories = categoryService.getAll().stream().filter(c -> c.getParentCategory() == null)
				.collect(Collectors.toList());

		// top keywords
		List<Object[]> topKeywordsRaw = searchKeyService.getTopKeywords(5);
		List<Map<String, Object>> topKeywords = new ArrayList<>();
		for (Object[] row : topKeywordsRaw) {
			Map<String, Object> map = new HashMap<>();
			map.put("keyword", row[0]);
			map.put("count", row[1]);
			topKeywords.add(map);
		}

		// ===================== MODEL =====================
		model.addAttribute("arrivals", arrivals);
		model.addAttribute("bestSellers", bestSellers);
		model.addAttribute("onSale", onSale);
		model.addAttribute("suggestions", suggestions);

		model.addAttribute("priceMap", priceMap);
		model.addAttribute("flashSaleMap", flashSaleMap);
		model.addAttribute("rootCategories", rootCategories);
		model.addAttribute("topKeywords", topKeywords);

		return "client/index";
	}

	private boolean isLoggedIn(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		if (session == null)
			return false;

		Object userId = session.getAttribute("userId");
		return userId != null;
	}

	/**
	 * ✅ Lấy shopId của user đăng nhập (nếu là seller/chủ shop). Bạn sửa key
	 * "shopId" thành đúng key bạn đang set trong session.
	 */
	private Integer getLoggedInShopId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		if (session == null)
			return null;

		Object shopIdObj = session.getAttribute("shopId"); // <-- đổi key nếu bạn đang dùng key khác
		if (shopIdObj == null)
			return null;

		try {
			if (shopIdObj instanceof Integer)
				return (Integer) shopIdObj;
			if (shopIdObj instanceof Long)
				return ((Long) shopIdObj).intValue();
			return Integer.parseInt(shopIdObj.toString());
		} catch (Exception ex) {
			return null;
		}
	}

	/**
	 * ✅ Ẩn sản phẩm thuộc shopId đang login (cần Product có getShop() hoặc
	 * getShopId() tuỳ entity của bạn)
	 */
	private List<Product> excludeShopProducts(List<Product> list, Integer shopIdToExclude) {
		if (list == null || list.isEmpty() || shopIdToExclude == null)
			return list;

		return list.stream().filter(Objects::nonNull).filter(p -> {
			// --- CÁCH 1: nếu Product có p.getShop().getShopId()
			if (p.getShopId() != null && p.getShopId() != null) {
				return !shopIdToExclude.equals(p.getShopId());
			}
			// --- CÁCH 2: nếu Product có p.getShopId()
			// return p.getShopId() == null || !shopIdToExclude.equals(p.getShopId());

			// nếu không có thông tin shop -> cứ cho hiển thị
			return true;
		}).collect(Collectors.toList());
	}

	private void addAllIds(Set<Integer> set, List<Product> list) {
		if (list == null)
			return;
		for (Product p : list) {
			if (p != null && p.getProductId() != null) {
				set.add(p.getProductId());
			}
		}
	}
}
