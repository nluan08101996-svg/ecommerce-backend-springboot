package projectSem4.com.service.admin;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.model.modelViews.CouponClientView;
import projectSem4.com.model.modelViews.ProductCartView;
import projectSem4.com.model.repositories.OrderRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.service.PlatformEarningService;
import projectSem4.com.service.client.ReviewService;
import projectSem4.com.service.client.ShopFollowerService;

@Service
public class ShopService {

	@Autowired
	private ShopRepository shopRepo;

	@Autowired
	private ProductRepository proRepo;

	@Autowired
	private OrderRepository orderRepo;
	@Autowired
	private PlatformEarningService pEService;
	@Autowired
	private ReviewService reviewService;
	@Autowired
	private ShopFollowerService sFService;
	
	private final ObjectMapper mapper;

	public ShopService() {
		this.mapper = new ObjectMapper();
		this.mapper.registerModule(new JavaTimeModule());
		this.mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
	}

	// ==================== ADMIN / BACKOFFICE ====================

	public Map<String, Object> searchAndPagi(int page, int size, String keyword, Double minRating, Integer status,
			String sortBy) {
		return shopRepo.searchAndPagi(page, size, keyword, minRating, status, sortBy);
	}

	public int getRepoHashCode() {
		return System.identityHashCode(shopRepo);
	}

	// chú ý: repo.findAllPaged(page, size) nên truyền đúng thứ tự
	public List<Shop> getAllShopPage(int pageNumber, int pageSize, String keyword) {
		// (Nếu repo có hỗ trợ keyword thì bạn update repo sau. Hiện bạn đang không dùng
		// keyword)
		return shopRepo.findAllPaged(pageNumber, pageSize);
	}

	public ShopView getShopByIdUsr(int userId) {
		return shopRepo.findByUserId(userId);
	}

	// ==================== ✅ BỔ SUNG CHO INTERCEPTOR ====================
	/**
	 * Interceptor gọi hàm này để lấy shopId theo userId (SELLER). Trả về Integer
	 * nullable để phân biệt "không có shop" (null) với shopId hợp lệ.
	 */
	public Integer findShopIdByOwnerUserId(Integer userId) {
		if (userId == null || userId <= 0)
			return null;
		try {
			int shopId = shopRepo.getShopIdByUserId(userId); // bạn đang có sẵn repo method này
			return (shopId > 0) ? shopId : null;
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * Tiện để set session.shopName trong Interceptor (optional).
	 */
	public String findShopNameByOwnerUserId(Integer userId) {
		if (userId == null || userId <= 0)
			return null;
		try {
			ShopView shop = shopRepo.findByUserId(userId);
			if (shop == null)
				return null;

			// tuỳ ShopView field tên gì: getShopName() / getName()
			try {
				// common case
				String name = (String) shop.getClass().getMethod("getShopName").invoke(shop);
				return (name != null && !name.isBlank()) ? name : null;
			} catch (Exception ignore) {
				// fallback: thử getName()
				try {
					String name = (String) shop.getClass().getMethod("getName").invoke(shop);
					return (name != null && !name.isBlank()) ? name : null;
				} catch (Exception ignored2) {
					return null;
				}
			}
		} catch (Exception e) {
			return null;
		}
	}
	// ===============================================================

	// giữ lại hàm cũ (nếu code khác đang dùng)
	public int getShopIdByUser(int userId) {
		return shopRepo.getShopIdByUserId(userId);
	}

	public String getShopNameById(int shopId) {
		return shopRepo.getShopNameById(shopId);
	}

	public ShopView getShopById(int shopId) {
		return shopRepo.findById(shopId);
	}

	public Map<String, Object> updateStatus(int shopId, int status) {
		try {
			var shop = shopRepo.findById(shopId);
			if (shop == null) {
				return Map.of("success", false, "message", "Shop not found");
			}

			var rs = shopRepo.updateStatusShop(shopId, status);
			if (rs) {
				return Map.of("success", true, "message", "Update status success");
			} else {
				return Map.of("success", false, "message", "Update status failed");
			}
		} catch (Exception e) {
			e.printStackTrace();
			return Map.of("success", false, "message", "Update status failed");
		}
	}

	public Map<String, Object> getShopDetail(int shopId) {
		try {
			Map<String, Object> res = new HashMap<>();
			Map<String, Object> stats = new HashMap<>();
			var shop = shopRepo.findById(shopId);
			if (shop == null) {
				return Map.of("error", "Shop not found");
			}
			res.put("shop", shop);

			var totalOrder = orderRepo.totalOrderByShop(shopId);
			stats.put("totalOrder", totalOrder);
			var totalProduct = proRepo.countByShopId(shopId);
			stats.put("totalProduct",totalProduct);
			var totalRevenue = pEService.getTotalShopNetIncome(shop.getShopId());
			var reviewAverage = reviewService.calculateAverageRating(shop.getShopId()); 
			var reviewCount = reviewService.countReviewsByShop(shopId);
			stats.put("totalRevenue",totalRevenue);
			stats.put("reviewAverage",reviewAverage);
			stats.put("reviewCount",reviewCount);
			var follow = sFService.countFollowers(shopId);
			stats.put("follow", follow);
			
			
			Address shopAd = null;
			String strAddress = "";
			if (shop.getAddress() != null) {
				Addresses addresses = Optional.ofNullable(shop.getAddress()).filter(s -> !s.trim().isEmpty()).map(s -> {
					try {
						return mapper.readValue(s, Addresses.class);
					} catch (IOException e) {
						throw new RuntimeException(e);
					}
				}).orElse(new Addresses());

				if (addresses.getShopAddresses() != null) {
					shopAd = addresses.getShopAddresses().getWarehouseAddress();
				}

				if (shopAd != null) {
					strAddress = shopAd.getStreet() + ", "
							+ shopAd.getWardName()  + ", " + shopAd.getDistrictName()  + ", " + shopAd.getProvinceName()  ;
					stats.put("strAddress", strAddress);
				}
			}

			res.put("stats", stats);
			return res;

		} catch (Exception e) {
			e.printStackTrace();
			return Map.of("error", "Get shop detail failed");
		}
	}

	// ==================== CLIENT / SHOP PAGE ====================

	public Map<String, Object> getShopClientPage(int shopId, int page, int size, String search, String sortBy) {
		Map<String, Object> res = new HashMap<>();
		try {
			ShopView shop = shopRepo.findById(shopId);
			if (shop == null) {
				res.put("error", "Shop not found");
				return res;
			}
			res.put("shop", shop);

			List<CouponClientView> coupons = shopRepo.findActiveCouponsByShop(shopId);
			res.put("coupons", coupons);

			Map<String, Object> productResult = proRepo.findProductsForShopClient(shopId, page, size, search, sortBy);

			@SuppressWarnings("unchecked")
			List<ProductCartView> products = (List<ProductCartView>) productResult.getOrDefault("products", List.of());

			int totalProducts = (int) productResult.getOrDefault("totalProducts", 0);
			int totalPages = (int) productResult.getOrDefault("totalPages", 0);

			res.put("products", products);
			res.put("totalProducts", totalProducts);
			res.put("totalPages", totalPages);
			res.put("currentPage", page);
			res.put("search", search == null ? "" : search);

			return res;
		} catch (Exception e) {
			e.printStackTrace();
			res.put("error", "Get shop client page failed");
			return res;
		}
	}

	// ==================== ADMIN: LIST ALL SHOPS (FOR MODAL PICKER)
	// ====================
	public List<ShopView> getAllShops() {
		try {
			// ✅ ưu tiên lấy đúng dữ liệu cần cho modal: shopId + shopName (+ status nếu có)
			return shopRepo.findAllForPicker();
		} catch (Exception e) {
			e.printStackTrace();

			// ===== fallback tạm (nếu bạn chưa kịp tạo findAllForPicker) =====
			try {
				// NOTE: nếu ShopRepository.findAllPaged trả về List<Shop> (entity)
				// thì cách này KHÔNG thể cast sang ShopView. Vì vậy fallback này chỉ dùng
				// khi findAllPaged của bạn trả về ShopView hoặc bạn tự map.
				// => Mình để return List.of() để tránh lỗi runtime.
				return List.of();
			} catch (Exception ignored) {
				return List.of();
			}
		}
	}
	public Long countShops() {
        return shopRepo.countAllShops();
    }
    
    public Long countActiveShops() {
        return shopRepo.countActiveShops();
    }
    public Integer countShopByStatus(Integer status) {
    	return shopRepo.getShopBystatus(status);
    }

}
