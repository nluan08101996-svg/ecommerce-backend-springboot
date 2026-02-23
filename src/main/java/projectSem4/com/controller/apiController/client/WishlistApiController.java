package projectSem4.com.controller.apiController.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.dto.WishlistItemDTO;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.client.HomeService;
import projectSem4.com.service.client.WishlistItemService;

@RestController
@RequestMapping("api/wishlist")
public class WishlistApiController {
	@Autowired
    private WishlistItemService wishlistItemService;

	@Autowired
	private FlashSaleItemService flashSaleItemService;

	@Autowired
	private HomeService homeService;


	// ================= PAGE =================

    @GetMapping({"","/"})
    public ResponseEntity<?> page(HttpServletRequest req, Model model) {
        Integer userId = (Integer) req.getAttribute("userId");
        if(userId == null) {
        	return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Missing access token"));
        }
        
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

		Map<String, Object> res = new HashMap<>();
		// 6️⃣ Model
		res.put("wishlistItems", items);
		res.put("totalWishlist", items != null ? items.size() : 0);
		res.put("priceMap", priceMap);
		res.put("flashSaleMap", flashSaleMap);

        return ResponseEntity.ok(Map.of("success", true, "data", res));
    }

	// ================= ACTIONS =================

    @PostMapping("/add")
	public ResponseEntity<?> add(@RequestParam(name = "productId") Integer productId, HttpServletRequest req) {
    	Integer userId = (Integer) req.getAttribute("userId");
        if(userId == null) {
        	return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Missing access token"));
        }

		var rs = wishlistItemService.addItemJson(new WishlistItemService.AddWishlistRequest(userId, productId, 1));
		return ResponseEntity.ok(rs);
	}

    @GetMapping("/delete/{wishlistId}")
	public ResponseEntity<?> delete(@PathVariable("wishlistId") Integer wishlistId, HttpServletRequest req) {
    	Integer userId = (Integer) req.getAttribute("userId");
        if(userId == null) {
        	return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Missing access token"));
        }

        var rs = wishlistItemService.removeById(wishlistId);
        return ResponseEntity.ok(rs);
    }

    @GetMapping("/delete-product/{productId}")
	public ResponseEntity<?> deleteByProduct(@PathVariable("productId") Integer productId, HttpServletRequest req) {
    	Integer userId = (Integer) req.getAttribute("userId");
        if(userId == null) {
        	return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Missing access token"));
        }

        var rs = wishlistItemService.removeByUserAndProduct(userId, productId);
        return  ResponseEntity.ok(rs);
    }

    @PostMapping("/{wishlistId}/status")
    public ResponseEntity<?> updateStatus(@PathVariable("wishlistId") Integer wishlistId,
			@RequestParam(name = "status") Integer status, HttpServletRequest req) {
    	Integer userId = (Integer) req.getAttribute("userId");
        if(userId == null) {
        	return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Missing access token"));
        }

        var rs = wishlistItemService.updateStatus(wishlistId, status);
        return ResponseEntity.ok(Map.of("message", rs));
    }
	
}
