package projectSem4.com.service.client;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.entities.ShopFollowers;
import projectSem4.com.model.repositories.ShopFollowerRepository;
import projectSem4.com.model.repositories.ShopRepository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class ShopFollowerService {

	@Autowired
	private ShopFollowerRepository followerRepo;

	@Autowired
	private ShopRepository shopRepo;

	/*
	 * ========================================================= FOLLOW / UNFOLLOW
	 * (CLIENT) =========================================================
	 */

	@Transactional
	public Map<String, Object> followShop(Integer shopId, Integer userId) {
		Map<String, Object> res = new HashMap<>();

		// 1) Validate login
		if (userId == null || userId <= 0) {
			res.put("success", false);
			res.put("message", "Bạn cần đăng nhập để theo dõi shop.");
			return res;
		}

		// 2) Validate shopId
		if (shopId == null || shopId <= 0) {
			res.put("success", false);
			res.put("message", "Shop không hợp lệ.");
			return res;
		}

		// 3) Check shop tồn tại (✅ dùng hàm wrapper cho đúng repo của bạn)
		Shop shop = getShopById(shopId);
		if (shop == null) {
			res.put("success", false);
			res.put("message", "Shop không tồn tại.");
			return res;
		}

		// 4) Không cho follow shop của chính mình (nếu Shop có owner userId)
		// 👉 Nếu Shop entity của bạn có field ownerUserId / userId thì mở comment dòng
		// dưới và sửa đúng field
		// Integer ownerId = shop.getUserId();
		// if (ownerId != null && ownerId.equals(userId)) { ... }

		// 5) Nếu đang follow rồi
		boolean isFollowing = followerRepo.isFollowing(shopId, userId);
		if (isFollowing) {
			res.put("success", true);
			res.put("message", "Bạn đã theo dõi shop này rồi.");
			res.put("following", true);
			res.put("followers", followerRepo.countFollowersByShop(shopId));
			return res;
		}

		// 6) Follow
		int affected = followerRepo.follow(shopId, userId);
		if (affected > 0) {
			res.put("success", true);
			res.put("message", "Theo dõi shop thành công.");
			res.put("following", true);
			res.put("followers", followerRepo.countFollowersByShop(shopId));
			return res;
		}

		res.put("success", false);
		res.put("message", "Theo dõi shop thất bại. Vui lòng thử lại.");
		return res;
	}

	@Transactional
	public Map<String, Object> unfollowShop(Integer shopId, Integer userId) {
		Map<String, Object> res = new HashMap<>();

		if (userId == null || userId <= 0) {
			res.put("success", false);
			res.put("message", "Bạn cần đăng nhập để bỏ theo dõi.");
			return res;
		}

		if (shopId == null || shopId <= 0) {
			res.put("success", false);
			res.put("message", "Shop không hợp lệ.");
			return res;
		}

		// Check shop tồn tại
		Shop shop = getShopById(shopId);
		if (shop == null) {
			res.put("success", false);
			res.put("message", "Shop không tồn tại.");
			return res;
		}

		boolean isFollowing = followerRepo.isFollowing(shopId, userId);
		if (!isFollowing) {
			res.put("success", true);
			res.put("message", "Bạn chưa theo dõi shop này.");
			res.put("following", false);
			res.put("followers", followerRepo.countFollowersByShop(shopId));
			return res;
		}

		int affected = followerRepo.unfollow(shopId, userId);
		if (affected > 0) {
			res.put("success", true);
			res.put("message", "Bỏ theo dõi thành công.");
			res.put("following", false);
			res.put("followers", followerRepo.countFollowersByShop(shopId));
			return res;
		}

		res.put("success", false);
		res.put("message", "Bỏ theo dõi thất bại. Vui lòng thử lại.");
		return res;
	}

	/*
	 * ========================================================= QUERY HELPERS
	 * =========================================================
	 */

	public boolean isFollowing(Integer shopId, Integer userId) {
		if (shopId == null || shopId <= 0)
			return false;
		if (userId == null || userId <= 0)
			return false;
		return followerRepo.isFollowing(shopId, userId);
	}

	public int countFollowers(Integer shopId) {
		if (shopId == null || shopId <= 0)
			return 0;
		return followerRepo.countFollowersByShop(shopId);
	}

	public ShopFollowers buildFollowEntity(int shopId, int userId) {
		ShopFollowers f = new ShopFollowers();
		f.setShopId(shopId);
		f.setUserId(userId);
		f.setStatus(1);
		f.setCreatedAt(LocalDateTime.now());
		f.setUpdatedAt(LocalDateTime.now());
		return f;
	}

	/*
	 * ========================================================= PRIVATE: SHOP
	 * LOOKUP (FIX HERE) =========================================================
	 */

	/**
	 * ✅ Bạn chỉ cần sửa hàm này cho khớp ShopRepository của bạn. Ví dụ repo của bạn
	 * có: - shopRepo.findShopById(int id) - shopRepo.getShopById(int id) -
	 * shopRepo.findByShopId(int id) - shopRepo.findShopByShopId(int id)
	 */
	private Shop getShopById(int shopId) {
		try {
			// ====== CHỌN 1 DÒNG ĐÚNG VỚI REPO CỦA BẠN ======

			// return shopRepo.findById(shopId); // nếu có
			// return shopRepo.getShopById(shopId); // nếu repo bạn đặt tên vậy
			// return shopRepo.findShopById(shopId); // nếu repo bạn đặt tên vậy
			// return shopRepo.findByShopId(shopId); // nếu repo bạn đặt tên vậy

			// ✅ Nếu chưa có hàm nào, cách chắc chắn nhất: thêm 1 hàm existsById / findOne
			// bằng SQL trong ShopRepository
			// Tạm thời return null để bạn sửa đúng 1 dòng trên:
			return shopRepo.findShopById(shopId); // <-- bạn sửa tên method này cho đúng

		} catch (Exception e) {
			return null;
		}
	}
}
