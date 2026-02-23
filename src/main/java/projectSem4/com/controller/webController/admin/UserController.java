// projectSem4.com.controller.admin.UserController
package projectSem4.com.controller.webController.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.entities.User;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.admin.UserService;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/admin/users")
public class UserController {
	@Autowired
	private UserService userService;
	@Autowired
	private ShopService shopService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // BUYERS
	@GetMapping({ "", "/", "/buyers" })
	public String buyers(Model model, @RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "size", defaultValue = "10") int size,
			@RequestParam(name = "role", required = false) String role) {

		List<User> data = userService.getAllBuyer(page, size);
        int total = userService.countBuyers(keyword);

		// Thêm role để sử dụng trong view
		model.addAttribute("role", role); // Kiểm tra role và hiển thị tab phù hợp
        model.addAttribute("buyers", data);
        model.addAttribute("buyerKeyword", keyword);
        model.addAttribute("buyerPage", page);
        model.addAttribute("buyerTotal", total);
        model.addAttribute("size", size);

        return "admin/user/userList";
    }

    // SELLERS
    @GetMapping("/sellers")
	public String sellers(Model model, @RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "size", defaultValue = "10") int size,
			@RequestParam(name = "role", required = false) String role) {

		// Get the list of sellers based on the page and size
		List<User> data = userService.getAllseller(page, size);
        int total = userService.countSellers(keyword);

		// Create a list to store shop data separately
		List<ShopView> shops = new ArrayList<>();

		// For each seller, retrieve the corresponding shop data (shopId)
		for (User user : data) {
			// Assuming getShopByIdUsr() method takes userId and returns a ShopView
			ShopView shopdata = shopService.getShopByIdUsr(user.getUserId());
			// Add the ShopView to the list
			shops.add(shopdata);
		}

		// Add necessary attributes to the model
		model.addAttribute("role", role); // Kiểm tra role và hiển thị tab phù hợp
        model.addAttribute("sellers", data);
		model.addAttribute("shops", shops); // Add the shop list here
        model.addAttribute("sellerKeyword", keyword);
        model.addAttribute("sellerPage", page);
        model.addAttribute("sellerTotal", total);
        model.addAttribute("size", size);

		return "admin/user/userList";
	}

	@PostMapping("/search")
	public String searchUsers(@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "role", required = false) String role,
			@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "size", defaultValue = "10") int size, Model model) {

		List<User> data;
		int total;

		if ("BUYER".equals(role)) {
			data = userService.searchBuyers(keyword, page, size);
			total = userService.countBuyers(keyword);
		} else if ("SELLER".equals(role)) {
			data = userService.searchSellers(keyword, page, size);
			total = userService.countSellers(keyword);
		} else {
			data = userService.searchSellers(keyword, page, size);
			total = userService.countSellers(keyword);
		}

		model.addAttribute("role", role);
		model.addAttribute("users", data);
		model.addAttribute("userKeyword", keyword);
		model.addAttribute("userPage", page);
		model.addAttribute("userTotal", total);
		model.addAttribute("size", size);

        return "admin/user/userList";
    }

    // Khóa/Mở
    @PostMapping("/{id}/toggle")
	public String toggle(@PathVariable int id, @RequestParam(name = "tab", defaultValue = "buyers") String tab) {
        userService.toggleStatus(id);
        return "redirect:/admin/users" + ("sellers".equals(tab) ? "/sellers" : "");
    }

    // Xóa user
    @PostMapping("/{id}/delete")
	public String delete(@PathVariable("id") int id, @RequestParam(name = "tab", defaultValue = "buyers") String tab,
			@RequestParam(name = "page", defaultValue = "1") int page) {
        userService.deleteUser(id);
        return "redirect:/admin/users/" + ("sellers".equals(tab) ? "sellers" : "buyers") + "?page=" + page;
    }

	@PostMapping("/{id}/lock")
	public String lockUserAccount(@PathVariable("id") int id,
			@RequestParam(name = "tab", defaultValue = "buyers") String tab,
			@RequestParam(name = "page", defaultValue = "1") int page) {
		String result = userService.lockUserAccount(id); // Gọi service để khóa tài khoản
		// Sau khi khóa tài khoản, điều hướng về trang tương ứng (Người mua hoặc Người
		// bán)
		return "redirect:/admin/users/" + ("sellers".equals(tab) ? "sellers" : "buyers") + "?page=" + page + "&result="
				+ result;
	}

	@PostMapping("/{id}/deactivate")
	public String deactivateUserAccount(@PathVariable("id") int id,
			@RequestParam(name = "tab", defaultValue = "buyers") String tab,
			@RequestParam(name = "page", defaultValue = "1") int page) {
		String result = userService.deactivateUserAccount(id); // Gọi service để ngừng hoạt động tài khoản
		return "redirect:/admin/users/" + ("sellers".equals(tab) ? "sellers" : "buyers") + "?page=" + page + "&result="
				+ result;
	}

	// Kích hoạt tài khoản người dùng
	@PostMapping("/{id}/activate")
	public String activateUserAccount(@PathVariable("id") int id,
			@RequestParam(name = "tab", defaultValue = "buyers") String tab,
			@RequestParam(name = "page", defaultValue = "1") int page) {
		String result = userService.activateUserAccount(id); // Gọi service để kích hoạt tài khoản
		return "redirect:/admin/users/" + ("sellers".equals(tab) ? "sellers" : "buyers") + "?page=" + page + "&result="
				+ result;
	}

	// Toggle tài khoản (chuyển đổi giữa các trạng thái)

    // Trang duyệt seller (nếu bạn muốn để riêng)
    @GetMapping("/approved")
    public String approvedSeller() {
        return "admin/user/seller_approvals";
    }

    @GetMapping("/{id}/edit")
	public String editUser(@PathVariable("id") int id, Model model) {
        User user = userService.getUserById(id);
        model.addAttribute("user", user);
        return "admin/user/editUser";
    }

}
