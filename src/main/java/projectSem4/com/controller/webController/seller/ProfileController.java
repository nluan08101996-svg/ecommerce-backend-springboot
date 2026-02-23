package projectSem4.com.controller.webController.seller;

import java.io.IOException;
import java.lang.management.PlatformLoggingMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.model.repositories.ShopFollowerRepository;
import projectSem4.com.service.PlatformEarningService;
import projectSem4.com.service.admin.ProductService;
import projectSem4.com.service.client.OrderService;
import projectSem4.com.service.client.ReviewService;
import projectSem4.com.service.client.ShopFollowerService;
import projectSem4.com.service.seller.ProfileService;

@Controller
@RequestMapping("/seller")
public class ProfileController {

	@Autowired
	private ProfileService profileService;
	
	@Autowired
	private ProductService productService;
	
	@Autowired
	private OrderService orderService;
	
	@Autowired
	private ReviewService reviewService;
	
	@Autowired
	private PlatformEarningService pEService;
	@Autowired
	private ShopFollowerService sFService;

	@GetMapping("/profile")
	public String index(Model model, HttpServletRequest request) {
		var data = profileService.loadProfile(request);
		if (data == null)
			return "redirect:/login";
		var shop = (ShopView) data.get("shopProfile");
		if (data.get("address").equals("")) {
			model.addAttribute("address", new Address());
		} else {
			model.addAttribute("address", data.get("address"));
		}
		var totalOrder = orderService.countOrdersByShopAndStatus(shop.getShopId(), 5); 
		var totalProduct = productService.countActiveProductsByShop(shop.getShopId());
		var totalRevenue = pEService.getTotalShopNetIncome(shop.getShopId());
		var review = reviewService.calculateAverageRating(shop.getShopId()); 
		model.addAttribute("shopProfile", data.get("shopProfile"));
		model.addAttribute("addressStr", data.get("addressStr"));
		model.addAttribute("totalOrder", totalOrder);
		model.addAttribute("totalProduct", totalProduct);
		model.addAttribute("totalRevenue", totalRevenue);
		model.addAttribute("review", review);

		return "seller/profile";
	}

	@PostMapping("/updateAddress")
	@ResponseBody
	public Map<String, Object> updateAddress(@org.springframework.web.bind.annotation.RequestBody Address newAddress,
			HttpServletRequest request, HttpSession session) {

		Integer userId = (Integer) session.getAttribute("userId");
		Integer shopId = (Integer) session.getAttribute("shopId");
		String oldAddressJson = (String) session.getAttribute("addressSS");
		
		

		return profileService.updateAddress(newAddress, userId, shopId, oldAddressJson);
	}

	// ✅ MULTIPART: nhận logo file + các field text
	@PostMapping(value = "/updateInfo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseBody
	public Map<String, Object> updateInfoShop(@RequestParam("shopName") String shopName,
			@RequestParam("description") String description, @RequestParam("phone") String phone,
			@RequestParam(value = "logo", required = false) MultipartFile logo, HttpServletRequest request,
			HttpSession session) {

		Map<String, Object> res = new HashMap<>();

		Integer userId = (Integer) session.getAttribute("userId");
		Integer shopId = (Integer) session.getAttribute("shopId");

		if (userId == null || shopId == null) {
			res.put("success", false);
			res.put("message", "Unauthorized.");
			return res;
		}

		Shop shop = new Shop();
		shop.setShopId(shopId);
		shop.setUserId(userId);
		shop.setShopName(shopName);
		shop.setDescription(description);
		shop.setUpdatedAt(LocalDateTime.now());

		// ✅ nếu có upload logo thì lưu file và set shop.setLogo(...)
		if (logo != null && !logo.isEmpty()) {

			// Validate basic
			String contentType = logo.getContentType();
			if (contentType == null || !contentType.startsWith("image/")) {
				res.put("success", false);
				res.put("message", "Logo must be an image file.");
				return res;
			}

			// giới hạn size 2MB
			long maxBytes = 2 * 1024 * 1024;
			if (logo.getSize() > maxBytes) {
				res.put("success", false);
				res.put("message", "Logo size must be <= 2MB.");
				return res;
			}

			try {
				// ✅ Lưu thật vào: D:/uploads/profile
				Path uploadDir = Paths.get("C:/data/uploads/profile");
				Files.createDirectories(uploadDir); // ✅ tạo folder nếu chưa có

				String original = logo.getOriginalFilename();
				String ext = "";
				if (original != null && original.contains(".")) {
					ext = original.substring(original.lastIndexOf("."));
				}

				String fileName = "shop_" + shopId + "_" + UUID.randomUUID() + ext;
				Path filePath = uploadDir.resolve(fileName);
				logo.transferTo(filePath.toFile());

				// ✅ Lưu đường dẫn public để <img th:src> load được
				// WebConfig sẽ map /uploads/** -> D:/uploads/
				String publicPath = "/uploads/profile/" + fileName;

				shop.setLogo(publicPath);

			} catch (IOException e) {
				res.put("success", false);
				res.put("message", "Failed to upload logo.");
				return res;
			}
		}

		// ✅ gọi service updateInfoShop (service sẽ tự update logo nếu có)
		return profileService.updateInfoShop(userId, shop, phone);
	}
}
