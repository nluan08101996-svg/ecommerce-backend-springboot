package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.Category;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.modelViews.CatNode;
import projectSem4.com.model.repositories.CategoryRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.admin.FlashSaleItemService;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/client/category")
public class CategoryClientController {

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private ProductVariantRepository productVariantRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private RestTemplate restTemplate;

	@Autowired
	private FlashSaleItemService flashSaleItemService;

	@GetMapping("{id}")
	public String detail(@PathVariable("id") Integer categoryId,
			@RequestParam(value = "page", defaultValue = "1") Integer page,
			@RequestParam(value = "size", defaultValue = "12") Integer size,
			@RequestParam(value = "sort", required = false) String sort,
			@RequestParam(value = "q", required = false) String q, Model model, HttpServletRequest request) {

		// ===================== 1) LOGIN STATE =====================
		HttpSession session = request.getSession(true);
		boolean isLoggedIn = ensureSessionFromJwtIfNeeded(session, request);
		model.addAttribute("isLoggedIn", isLoggedIn);

		// ✅ lấy shopId hiện tại (nếu user là shop/seller)
		Integer currentShopId = getCurrentShopId(session);
		model.addAttribute("currentShopId", currentShopId);

		// ===================== 2) LIMIT when guest =====================
		if (!isLoggedIn) {
			if (page == null || page < 1)
				page = 1;
			if (page > 1) {
				return "redirect:/client/category/" + categoryId + "?page=1&size=9"
						+ (sort != null ? "&sort=" + sort : "") + (q != null ? "&q=" + q : "");
			}
			size = 9;
			page = 1;
		}

		// ===================== 3) CATEGORY TREE + BREADCRUMB from API
		// =====================
		String baseApi = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/category").toUriString();

		List<ApiCategory> roots = apiGetList(baseApi + "/roots");

		Map<Integer, Integer> parentMap = new HashMap<>(); // childId -> parentId
		Map<Integer, ApiCategory> catMap = new HashMap<>(); // id -> category info

		List<CatNode> catTree = new ArrayList<>();
		for (ApiCategory r : roots) {
			catMap.put(r.categoryId, r);
			parentMap.put(r.categoryId, 0);
			CatNode node = buildNodeFromApi(r, baseApi, parentMap, catMap);
			catTree.add(node);
		}
		model.addAttribute("catTree", catTree);

		Category current;
		ApiCategory curApi = catMap.get(categoryId);
		if (curApi != null) {
			current = new Category();
			current.setCategoryId(curApi.categoryId);
			current.setCategoryName(curApi.categoryName);
			current.setCategoryOption(curApi.categoryOption);
			Integer pid = parentMap.get(categoryId);
			if (pid != null && pid != 0)
				current.setParentCategory(pid);
		} else {
			current = categoryRepository.findById(categoryId);
		}

		model.addAttribute("category", current);
		model.addAttribute("categoryId", categoryId);

		model.addAttribute("breadcrumbChain", buildBreadcrumbChainFromApi(categoryId, parentMap, catMap, current));

		// gom all categoryIds (self + descendants)
		Set<Integer> catIdsSet = new LinkedHashSet<>();
		catIdsSet.add(categoryId);
		collectDescendantIdsFromTree(catTree, categoryId, catIdsSet);
		List<Integer> catIds = new ArrayList<>(catIdsSet);

		// ===================== 4) PRODUCTS (VISIBLE ONLY) =====================
		String keyword = (q == null) ? "" : q.trim();

		// ✅ lấy sản phẩm đã lọc: Status=1 + (exclude current shop if exists)
		List<Product> products = productRepository.findByCategoryIdsAndKeywordPagedSortedExcludeShop(catIds, keyword,
				page, size, sort, currentShopId);

		int total = productRepository.countByCategoryIdsAndKeywordExcludeShop(catIds, keyword, currentShopId);

		// ===================== 5) PRICE MAP + FLASH SALE MAP =====================
		Map<Integer, Double> priceMap = buildMinPriceMap(products);

		Map<Integer, FlashSaleForProductDTO> flashSaleMap = new HashMap<>();
		if (products != null && !products.isEmpty()) {
			for (Product p : products) {
				if (p == null || p.getProductId() == null)
					continue;

				FlashSaleForProductDTO dto = flashSaleItemService.getActiveFlashSaleByProductId(p.getProductId());
				if (dto != null) {
					flashSaleMap.put(p.getProductId(), dto);

					// override price nếu có sale price
					if (dto.getSalePrice() != null) {
						priceMap.put(p.getProductId(), dto.getSalePrice());
					}
				}
			}
		}

		model.addAttribute("priceMap", priceMap);
		model.addAttribute("flashSaleMap", flashSaleMap);

		// ===================== 6) CAT-COUNT (CHỈ ĐẾM SẢN PHẨM THẤY ĐƯỢC)
		// =====================
		// ✅ chỉ đếm status=1 và loại trừ shop hiện tại (nếu có)
		Map<Integer, Long> categoryCounts = new HashMap<>();

		// chỉ đếm những category có trong tree/api map (giống bạn đang làm)
		for (Integer cid : catMap.keySet()) {
			long cnt = productRepository.countByCategoryIdExcludeShop(cid, currentShopId);
			categoryCounts.put(cid, cnt);
		}
		model.addAttribute("categoryCounts", categoryCounts);

		// ===================== 7) PAGING INFO =====================
		int totalPages = (int) Math.ceil(total / (double) size);
		int from = (total == 0) ? 0 : (page - 1) * size + 1;
		int to = (total == 0) ? 0 : Math.min(page * size, total);

		model.addAttribute("products", products);
		model.addAttribute("page", page);
		model.addAttribute("size", size);
		model.addAttribute("sort", sort);
		model.addAttribute("q", q);
		model.addAttribute("total", total);
		model.addAttribute("totalPages", totalPages);
		model.addAttribute("from", from);
		model.addAttribute("to", to);

		if (!isLoggedIn) {
			model.addAttribute("guestLimit", true);
			model.addAttribute("guestMax", 9);
		}

		return "client/category/categoryDetail";
	}

	// ===================== GET CURRENT SHOP ID =====================
	// Bạn cần đảm bảo lúc login shop, bạn set session.setAttribute("shopId",
	// shopId)
	private Integer getCurrentShopId(HttpSession session) {
		if (session == null)
			return null;

		Object v = session.getAttribute("shopId");
		if (v == null)
			return null;

		if (v instanceof Integer)
			return (Integer) v;
		if (v instanceof Number)
			return ((Number) v).intValue();
		try {
			return Integer.parseInt(String.valueOf(v));
		} catch (Exception e) {
			return null;
		}
	}

	/* ===================== JWT -> SESSION ===================== */
	private boolean ensureSessionFromJwtIfNeeded(HttpSession session, HttpServletRequest request) {
		if (session != null && session.getAttribute("userId") != null)
			return true;

		String accessToken = getCookieValue(request.getCookies(), "ACCESS_TOKEN");
		if (accessToken == null)
			return false;

		try {
			if (!jwtProvider.validateToken(accessToken))
				return false;

			var claim = jwtProvider.extractAllClaims(accessToken);
			Integer userId = (Integer) claim.get("userId");
			@SuppressWarnings("unchecked")
			List<String> roles = (List<String>) claim.get("roles");

			if (userId != null) {
				session.setAttribute("userId", userId);
				if (roles != null)
					session.setAttribute("roles", roles);

				// ✅ Nếu JWT có shopId thì set luôn để dùng lọc
				Object shopIdObj = claim.get("shopId"); // nếu bạn có nhét shopId vào token
				Integer shopId = toInt(shopIdObj);
				if (shopId != null)
					session.setAttribute("shopId", shopId);

				return true;
			}
		} catch (Exception ignored) {
		}
		return false;
	}

	private String getCookieValue(Cookie[] cookies, String name) {
		if (cookies == null)
			return null;
		for (Cookie c : cookies) {
			if (name.equals(c.getName()))
				return c.getValue();
		}
		return null;
	}

	/* ===================== API CALL HELPERS ===================== */
	private List<ApiCategory> apiGetList(String url) {
		ResponseEntity<List<Map<String, Object>>> res = restTemplate.exchange(url, HttpMethod.GET, null,
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});

		List<Map<String, Object>> body = res.getBody();
		if (body == null)
			return List.of();

		List<ApiCategory> out = new ArrayList<>();
		for (Map<String, Object> m : body) {
			ApiCategory c = new ApiCategory();
			c.categoryId = toInt(m.get("categoryId"));
			c.categoryName = Objects.toString(m.get("categoryName"), "");
			c.categoryOption = Objects.toString(m.get("categoryOption"), null);
			if (c.categoryId != null)
				out.add(c);
		}
		return out;
	}

	private Integer toInt(Object v) {
		if (v == null)
			return null;
		if (v instanceof Integer)
			return (Integer) v;
		if (v instanceof Number)
			return ((Number) v).intValue();
		try {
			return Integer.parseInt(String.valueOf(v));
		} catch (Exception e) {
			return null;
		}
	}

	private CatNode buildNodeFromApi(ApiCategory c, String baseApi, Map<Integer, Integer> parentMap,
			Map<Integer, ApiCategory> catMap) {

		Category entity = new Category();
		entity.setCategoryId(c.categoryId);
		entity.setCategoryName(c.categoryName);
		entity.setCategoryOption(c.categoryOption);

		CatNode node = new CatNode(entity);

		String childUrl = baseApi + "/children?parentId=" + c.categoryId;
		List<ApiCategory> children = apiGetList(childUrl);

		List<CatNode> childNodes = new ArrayList<>();
		for (ApiCategory ch : children) {
			catMap.put(ch.categoryId, ch);
			parentMap.put(ch.categoryId, c.categoryId);
			childNodes.add(buildNodeFromApi(ch, baseApi, parentMap, catMap));
		}

		node.setChildren(childNodes);
		return node;
	}

	/* ===================== DESCENDANTS FROM TREE ===================== */
	private void collectDescendantIdsFromTree(List<CatNode> roots, Integer targetId, Set<Integer> out) {
		CatNode target = findNode(roots, targetId);
		if (target == null)
			return;
		collectAllChildIds(target, out);
	}

	private CatNode findNode(List<CatNode> nodes, Integer id) {
		if (nodes == null)
			return null;
		for (CatNode n : nodes) {
			if (n.getCategory() != null && Objects.equals(n.getCategory().getCategoryId(), id))
				return n;
			CatNode found = findNode(n.getChildren(), id);
			if (found != null)
				return found;
		}
		return null;
	}

	private void collectAllChildIds(CatNode node, Set<Integer> out) {
		if (node.getChildren() == null)
			return;
		for (CatNode ch : node.getChildren()) {
			if (ch.getCategory() != null && ch.getCategory().getCategoryId() != 0) {
				out.add(ch.getCategory().getCategoryId());
			}
			collectAllChildIds(ch, out);
		}
	}

	/* ===================== PRICE MAP ===================== */
	private Map<Integer, Double> buildMinPriceMap(List<Product> products) {
		Map<Integer, Double> map = new HashMap<>();
		if (products == null)
			return map;

		for (Product p : products) {
			if (p == null || p.getProductId() == null)
				continue;

			List<ProductVariant> vars = productVariantRepository.findByProductId(p.getProductId());
			Double min = null;
			if (vars != null && !vars.isEmpty()) {
				min = vars.stream().map(ProductVariant::getPrice).filter(Objects::nonNull).min(Double::compareTo)
						.orElse(null);
			}
			map.put(p.getProductId(), min);
		}
		return map;
	}

	/* ===================== BREADCRUMB FROM API MAP ===================== */
	private List<Category> buildBreadcrumbChainFromApi(Integer categoryId, Map<Integer, Integer> parentMap,
			Map<Integer, ApiCategory> catMap, Category fallbackCurrent) {

		LinkedList<Category> chain = new LinkedList<>();
		Integer cur = categoryId;
		int safe = 0;

		while (cur != null && cur != 0 && safe++ < 50) {
			ApiCategory info = catMap.get(cur);

			Category c = new Category();
			if (info != null) {
				c.setCategoryId(info.categoryId);
				c.setCategoryName(info.categoryName);
				c.setCategoryOption(info.categoryOption);
				Integer pid = parentMap.get(cur);
				if (pid != null && pid != 0)
					c.setParentCategory(pid);
			} else if (Objects.equals(cur, categoryId) && fallbackCurrent != null) {
				c = fallbackCurrent;
			} else {
				break;
			}

			chain.addFirst(c);
			Integer pid = parentMap.get(cur);
			cur = (pid == null || pid == 0) ? null : pid;
		}
		return chain;
	}

	/* ===================== SIMPLE DTO FOR API ===================== */
	private static class ApiCategory {
		Integer categoryId;
		String categoryName;
		String categoryOption;
	}
}
