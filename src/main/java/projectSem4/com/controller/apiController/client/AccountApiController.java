package projectSem4.com.controller.apiController.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.mindrot.jbcrypt.BCrypt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import projectSem4.com.dto.ChangePasswordRequest;
import projectSem4.com.dto.ProfileUpdateRequest;
import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.User;
import projectSem4.com.model.enums.OrderStatus;
import projectSem4.com.model.modelViews.OrderView;
import projectSem4.com.model.repositories.UserRepository;
import projectSem4.com.service.admin.UserService;
import projectSem4.com.service.client.CheckoutService;
import projectSem4.com.service.client.OrderService;
import projectSem4.com.service.seller.ShipmentService;
import projectSem4.com.service.shipper.ShipperService;

@RestController
@RequestMapping("api/account")
public class AccountApiController {
	@Autowired
	private UserRepository userRepository;

	@Autowired
	private UserService userService;

	@Autowired
	private CheckoutService checkService;

	// Nên chuyển sang cấu hình trong application.properties/yml
	private static final String UPLOAD_DIR = "D:/uploads/";

	@GetMapping({ "", "/" })
	public ResponseEntity<?> myAccount(HttpServletRequest request) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}
		me.setPasswordHash("");
		List<Address> addresses = checkService.extractAddresses(me);
		res.put("lAddress", addresses);
		res.put("success", true);
		res.put("data", me);
		return ResponseEntity.ok(res);
	}

	@PostMapping("/profile")
	public ResponseEntity<?> updateProfile(@Valid @RequestParam ProfileUpdateRequest form,
			HttpServletRequest request) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}

		String addressDefault = null;
		List<Address> lAddress = checkService.extractAddresses(me);
		if (me.getAddresses() != null) {
			var ad = lAddress.stream().filter(a -> a.isDefault() == true).findFirst().orElse(null);
		}

		me.setFullName(trimOrNull(form.getFullName()));
		me.setPhoneNumber(trimOrNull(form.getPhoneNumber()));
		me.setUpdatedAt(LocalDateTime.now());

		var a = userRepository.updateUser(me);
		return ResponseEntity.ok(a);
	}

	@PostMapping("/changePassword")
	public ResponseEntity<?> changePassword(@RequestBody ChangePasswordRequest form,
 HttpServletRequest request) {

		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}
		try {
			// hash mật khẩu mới với jBCrypt
			String newHash = BCrypt.hashpw(form.getNewPassword(), BCrypt.gensalt(12));
			var rs = userRepository.updatePassword(me.getUserId(), newHash);
			if (rs <= 0) {
				res.put("success", false);
				res.put("error", "Change password failed. Please fix the errors below.");
				return ResponseEntity.ok(res);
			}
			res.put("success", true);
			res.put("message", "Password changed successfully.");
			return ResponseEntity.ok(res);
		} catch (Exception e) {
			res.put("success", false);
			res.put("error", "Change password failed. Please fix the errors below.");
			// TODO: handle exception
			return ResponseEntity.ok(res);
		}
	}

	@GetMapping("/address/{id}")
	@ResponseBody
	public ResponseEntity<?> getAddressById(@PathVariable("id") String id, HttpServletRequest request,
			HttpSession session) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}
		try {
			List<Address> lAddress = checkService.extractAddresses(me);

			Address add = lAddress.stream().filter(a -> id.equals(a.getId())).findFirst().orElse(null);
			if (add == null) {
				res.put("success", false);
				res.put("message", "Address not found.");
				return ResponseEntity.ok(res);
			}
			res.put("success", true);
			res.put("data", add);
			return ResponseEntity.ok(res);
		} catch (Exception e) {
			e.printStackTrace();
			res.put("success", false);
			res.put("message", "An error occurred, please try again later.");
			return ResponseEntity.ok(res);
		}
	}

	@PostMapping("/address/update")
	public ResponseEntity<?> updateAddress(@RequestParam("addressesJson") String addressesJson,
			HttpServletRequest request) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}

		if (addressesJson == null || addressesJson.isBlank()) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "empty data."));
		}

		try {
			ObjectMapper mapper = new ObjectMapper();
			Address addressUpdate = mapper.readValue(addressesJson, Address.class);

			// Lấy danh sách địa chỉ hiện có
			List<Address> addressCus = checkService.extractAddresses(me);

			boolean found = false;
			for (Address addr : addressCus) {
				if (addr.getId().equals(addressUpdate.getId())) {
					// Cập nhật fields
					addr.setStreet(addressUpdate.getStreet());
					addr.setWardCode(addressUpdate.getWardCode());
					addr.setWardName(addressUpdate.getWardName());
					addr.setDistrictId(addressUpdate.getDistrictId());
					addr.setDistrictName(addressUpdate.getDistrictName());
					addr.setProvinceId(addressUpdate.getProvinceId());
					addr.setProvinceName(addressUpdate.getProvinceName());
					addr.setPhone(addressUpdate.getPhone());
					found = true;
				}
				// Nếu đang set default => reset các cái khác
				if (addressUpdate.isDefault()) {
					addr.setDefault(false);
				}
			}

			if (!found) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Address not found."));
			}

			// Set default cho địa chỉ mới update nếu cần
			if (addressUpdate.isDefault()) {
				addressCus.stream().filter(a -> a.getId().equals(addressUpdate.getId()))
						.forEach(a -> a.setDefault(true));
			}

			// Save lại JSON
			Addresses wrapper = mapper.readValue(me.getAddresses(), Addresses.class);
			wrapper.setCustomerAddresses(addressCus);
			String json = mapper.writeValueAsString(wrapper);

			me.setAddresses(json);
			me.setUpdatedAt(LocalDateTime.now());
			int rows = userRepository.updateAddressCus(me);

			if (rows == 1) {
				res.put("success", true);
				res.put("message", "Address updated successfully.");
			} else {
				res.put("success", false);
				res.put("message", "Address update failed.");
			}
			return ResponseEntity.ok(res);
		} catch (Exception e) {
			e.printStackTrace();
			res.put("success", false);
			res.put("message", "An error occurred, please try again later.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(res);
		}
	}

	@PostMapping("/address/add")
	public ResponseEntity<?> saveAddress(@RequestParam("addressesJson") String addressesJson,
			HttpServletRequest request) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}

		if (addressesJson.isEmpty() || "".equals(addressesJson)) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "empty data."));
		}
		try {
			ObjectMapper mapper = new ObjectMapper();
			Address addressNew = mapper.readValue(addressesJson, Address.class);

			List<Address> addressCus = new ArrayList<Address>();
            Addresses addresses = new Addresses(); 
            if(me.getAddresses() != null) {
        				var add = checkService.extractAddresses(me);
        				if(add != null) {
        					addressCus = add;
        				}
        				addresses = mapper.readValue(me.getAddresses(), Addresses.class);
        	} 
			addressNew.setId(UUID.randomUUID().toString());
			addressCus.add(addressNew);
			addresses.setCustomerAddresses(addressCus);

			// Lưu JSON thẳng vào cột addresses
			String json = mapper.writeValueAsString(addresses);
			me.setAddresses(json);
			me.setUpdatedAt(LocalDateTime.now());
			var a = userRepository.updateAddressCus(me);
			if (a >= 1) {
				res.put("success", true);
				res.put("message", "Add address success.");

			} else {
				res.put("success", false);
				res.put("message", "Add address failed.");
			}
			return ResponseEntity.ok(res);
		} catch (Exception e) {
			e.printStackTrace();
			res.put("success", false);
			res.put("message", "An error occurred, please try again later.");
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(res);
		}

	}

	@PostMapping("/avatar")
	public ResponseEntity<?> uploadAvatar(@RequestParam("avatar") MultipartFile file, HttpServletRequest request,
			RedirectAttributes ra) {
		Map<String, Object> res = new HashMap<>();
		Integer userId = (Integer) request.getAttribute("userId");
		if (userId == null) {
			return ResponseEntity.status(401).body(Map.of("message", "Unauthorized"));
		}
		var me = userService.getUserById(userId);
		if (me == null) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "User does not exist."));
		}

		// Kiểm tra rỗng
		if (file == null || file.isEmpty()) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Please select an image to upload."));
		}

		// Kiểm tra content type an toàn
		String contentType = file.getContentType();
		if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid image file type."));
		}

		// Chỉ cho phép 1 số đuôi
		String ext = getFileExt(file.getOriginalFilename());
		if (!isAllowedImageExt(ext)) {
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Only JPG, JPEG, PNG, WEBP are allowed."));
		}

		// Kích thước
		long size = file.getSize();
		if (size > 10 * 1024 * 1024L) { // 10MB
			return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Image size exceeds 10MB."));
		}

		// Tạo thư mục nếu chưa có
		try {
			Files.createDirectories(Paths.get(UPLOAD_DIR));
		} catch (IOException e) {
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("success", false, "message", "An error occurred, please try again later."));
		}

		// Tạo tên file ngẫu nhiên để tránh trùng
		String newName = UUID.randomUUID().toString().replace("-", "") + ext.toLowerCase();

		// Lưu file
		Path target = Paths.get(UPLOAD_DIR, newName).normalize();
		try {
			// Ngăn path traversal
			if (!target.toAbsolutePath().startsWith(Paths.get(UPLOAD_DIR).toAbsolutePath())) {
				return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("success", false, "message", "Invalid file name."));
			}
			file.transferTo(target.toFile());
		} catch (IOException e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("success", false, "message", "Error saving image."));
			
		}

		// Xoá ảnh cũ nếu có
		

		// Cập nhật DB
		me.setImage(newName);
		me.setUpdatedAt(LocalDateTime.now());
		var a = userRepository.updateImage(me.getUserId(), newName);
		if(a <= 0) {
			res.put("success", false);
			res.put("message", "Avatar updated failed.");
			return ResponseEntity.ok(res);
		}
		deleteQuietly(me.getImage());
		res.put("success", true);
		res.put("message", "Avatar updated successfully.");
		return ResponseEntity.ok(res);
	}
	// ===== helpers =====
	private static String trimOrNull(String s) {
		if (s == null)
			return null;
		String t = s.trim();
		return t.isEmpty() ? null : t;
	}

	private static String nz(String s) {
		return s == null ? "" : s;
	}

	// ===== helpers dành cho ảnh =====
	private static String getFileExt(String filename) {
		if (filename == null)
			return "";
		String fn = filename.trim();
		int dot = fn.lastIndexOf('.');
		return (dot >= 0) ? fn.substring(dot).toLowerCase() : "";
	}

	private static boolean isAllowedImageExt(String ext) {
		return ".jpg".equalsIgnoreCase(ext) || ".jpeg".equalsIgnoreCase(ext) || ".png".equalsIgnoreCase(ext)
				|| ".webp".equalsIgnoreCase(ext);
	}

	private void deleteQuietly(String fileName) {
		try {
			if (fileName == null || fileName.isBlank())
				return;
			Path p = Paths.get(UPLOAD_DIR, fileName).normalize();
			if (p.toAbsolutePath().startsWith(Paths.get(UPLOAD_DIR).toAbsolutePath())) {
				Files.deleteIfExists(p);
			}
		} catch (Exception ignore) {
		}
	}
}
