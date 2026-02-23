package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.Product;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.client.HomeService;

import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("")
public class FlashsalesController {

	@Autowired
	private FlashSaleItemService flashSaleItemService;

	@Autowired
	private HomeService homeService;

	@GetMapping("/flashsales")
	public String index(@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "size", defaultValue = "24") int size,
			@RequestParam(name = "sortBy", defaultValue = "ending") String sortBy,
			@RequestParam(name = "status", defaultValue = "ONGOING") String status,
			@RequestParam(name = "q", required = false) String q,
			Model model,
			HttpServletRequest req) {

		Integer currentShopId = getCurrentShopId(req);

		// 1) ids theo status + search + sort
		List<Integer> ids = flashSaleItemService.clientListProductIds(page, size, sortBy, status, q);
		int total = flashSaleItemService.clientCountProductIds(status, q);

		// 2) products theo đúng thứ tự ids
		List<Product> resultsRaw = homeService.findProductsByIdsKeepOrder(ids);

		// ✅ lọc bỏ sản phẩm thuộc shop đang đăng nhập
		List<Product> results = filterOutShopProducts(resultsRaw, currentShopId);

		// 3) basePriceMap = giá gốc trước khi giảm (min variant)
		Map<Integer, Double> basePriceMap = homeService.buildMinPriceMap(results, List.of(), List.of(), List.of());

		// 4) priceMap = giá hiển thị
		Map<Integer, Double> priceMap = new HashMap<>(basePriceMap);

		// 5) flashSaleMap
		Map<Integer, FlashSaleForProductDTO> flashSaleMap = new HashMap<>();

		for (Product p : results) {
			if (p == null || p.getProductId() == null) continue;

			Integer pid = p.getProductId();
			FlashSaleForProductDTO dto = flashSaleItemService.getActiveFlashSaleByProductId(pid);

			if (dto != null) {
				if (basePriceMap.get(pid) != null) dto.setBasePrice(basePriceMap.get(pid));
				flashSaleMap.put(pid, dto);

				if (dto.getSalePrice() != null) priceMap.put(pid, dto.getSalePrice());
			}
		}

		int totalPages = (int) Math.ceil(total / (double) size);
		if (totalPages <= 0) totalPages = 1;

		model.addAttribute("results", results);
		model.addAttribute("basePriceMap", basePriceMap);
		model.addAttribute("priceMap", priceMap);
		model.addAttribute("flashSaleMap", flashSaleMap);

		model.addAttribute("page", page);
		model.addAttribute("size", size);
		model.addAttribute("totalPages", totalPages);

		model.addAttribute("sortBy", sortBy);
		model.addAttribute("status", status);
		model.addAttribute("q", q);

		model.addAttribute("flashSale", null);

		return "client/flashsales";
	}

	private Integer getCurrentShopId(HttpServletRequest req) {
		HttpSession session = req.getSession(false);
		if (session == null) return null;

		Object shopIdObj = session.getAttribute("shopId");
		if (shopIdObj == null) return null;

		if (shopIdObj instanceof Integer) return (Integer) shopIdObj;
		if (shopIdObj instanceof String s) {
			try { return Integer.parseInt(s); } catch (Exception ignored) {}
		}
		return null;
	}

	private List<Product> filterOutShopProducts(List<Product> list, Integer shopIdToHide) {
		if (list == null) return List.of();
		if (shopIdToHide == null) return list;

		return list.stream()
				.filter(Objects::nonNull)
				.filter(p -> p.getShopId() == null
						|| p.getShopId() == null
						|| !shopIdToHide.equals(p.getShopId()))
				.collect(Collectors.toList());
	}
}
