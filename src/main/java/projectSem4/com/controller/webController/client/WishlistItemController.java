package projectSem4.com.controller.webController.client;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import projectSem4.com.dto.WishlistItemDTO;
import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.service.client.WishlistItemService;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.client.HomeService;

import java.util.*;

@Controller
@RequestMapping("/client/wishlist")
public class WishlistItemController {

    @Autowired
    private WishlistItemService wishlistItemService;

	@Autowired
	private FlashSaleItemService flashSaleItemService;

	@Autowired
	private HomeService homeService;

	/** ===== Helpers ===== */

    private Integer currentUserId(HttpServletRequest req) {
        HttpSession ss = req.getSession(false);
		if (ss == null)
			return null;

        Object uid = ss.getAttribute("userId");
		if (uid instanceof Integer)
			return (Integer) uid;
		if (uid instanceof Number)
			return ((Number) uid).intValue();

        Object user = ss.getAttribute("currentUser");
        if (user != null) {
            try {
                Object val = user.getClass().getMethod("getUserId").invoke(user);
				if (val instanceof Integer)
					return (Integer) val;
				if (val instanceof Number)
					return ((Number) val).intValue();
			} catch (Exception ignore) {
			}
        }
        return null;
    }

	// ================= PAGE =================

    @GetMapping("")
    public String page(HttpServletRequest req, Model model) {
        Integer userId = currentUserId(req);
		if (userId == null)
			return "redirect:/client/login";

		// 1️⃣ Wishlist items
        List<WishlistItemDTO> items = wishlistItemService.getUserWishlistDTO(userId);

		// 2️⃣ Collect productIds
		Set<Integer> productIds = new HashSet<>();
		if (items != null) {
			for (WishlistItemDTO it : items) {
				if (it.getProductId() != null) {
					productIds.add(it.getProductId());
				}
			}
		}

		// 3️⃣ Base price map (min price)
		Map<Integer, Double> priceMap = homeService.buildMinPriceMapByIds(productIds);

		// 4️⃣ Flash sale map (ONE query)
		Map<Integer, FlashSaleForProductDTO> flashSaleMap = flashSaleItemService
				.getActiveFlashSaleMapByProductIds(productIds);

		// 5️⃣ Override price with flash sale price
		if (flashSaleMap != null && !flashSaleMap.isEmpty()) {
			for (Map.Entry<Integer, FlashSaleForProductDTO> e : flashSaleMap.entrySet()) {
				FlashSaleForProductDTO dto = e.getValue();
				if (dto != null && dto.getSalePrice() != null) {
					priceMap.put(e.getKey(), dto.getSalePrice());
				}
			}
		}

		// 6️⃣ Model
        model.addAttribute("wishlistItems", items);
        model.addAttribute("totalWishlist", items != null ? items.size() : 0);
		model.addAttribute("priceMap", priceMap);
		model.addAttribute("flashSaleMap", flashSaleMap);

        return "client/wishlist/index";
    }

	// ================= ACTIONS =================

    @PostMapping("/add")
	public String add(@RequestParam(name = "productId") Integer productId, HttpServletRequest req) {
		Integer userId = currentUserId(req);
		if (userId == null)
			return "redirect:/client/login";

		wishlistItemService.addItemJson(new WishlistItemService.AddWishlistRequest(userId, productId, 1));
		return "redirect:/client/wishlist";
	}

    @GetMapping("/delete/{wishlistId}")
	public String delete(@PathVariable("wishlistId") Integer wishlistId, HttpServletRequest req) {
		Integer userId = currentUserId(req);
		if (userId == null)
			return "redirect:/client/login";

        wishlistItemService.removeById(wishlistId);
        return "redirect:/client/wishlist";
    }

    @GetMapping("/delete-product/{productId}")
	public String deleteByProduct(@PathVariable("productId") Integer productId, HttpServletRequest req) {
		Integer userId = currentUserId(req);
		if (userId == null)
			return "redirect:/client/login";

        wishlistItemService.removeByUserAndProduct(userId, productId);
        return "redirect:/client/wishlist";
    }

    @PostMapping("/{wishlistId}/status")
    public String updateStatus(@PathVariable("wishlistId") Integer wishlistId,
			@RequestParam(name = "status") Integer status, HttpServletRequest req) {
		Integer userId = currentUserId(req);
		if (userId == null)
			return "redirect:/client/login";

        wishlistItemService.updateStatus(wishlistId, status);
        return "redirect:/client/wishlist";
    }
}
