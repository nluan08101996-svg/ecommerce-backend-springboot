package projectSem4.com.service.admin;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import projectSem4.com.model.entities.User;
import projectSem4.com.model.repositories.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<User> getBuyers(String keyword, int page, int size) {
        // Xử lý dữ liệu trước khi trả ra
		List<User> buyers = userRepository.findByRolePaged("BUYER", keyword, page, size);

		return buyers;
	}

	public List<User> getAllBuyer(int page, int size) {
		// Xử lý dữ liệu trước khi trả ra
		List<User> buyers = userRepository.getAllBuyers("BUYER", page, size);

		return buyers;
	}

	public List<User> getAllseller(int page, int size) {
		// Xử lý dữ liệu trước khi trả ra
		List<User> buyers = userRepository.getAllSellers("BUYER", page, size);

        return buyers;
    }

    public int countBuyers(String keyword) {
		return userRepository.countByRole("BUYER", keyword);
    }

    public List<User> getSellers(String keyword, int page, int size) {
        List<User> sellers = userRepository.findByRolePaged("SELLER", keyword, page, size);

        return sellers;
    }

    public int countSellers(String keyword) {
        return userRepository.countByRole("SELLER", keyword);
    }

    public User getUserById(int id) {
        return userRepository.findById(id);
    }

    public void toggleStatus(int id) {
        userRepository.toggleStatus(id);
    }

    public void deleteUser(int id) {
        userRepository.deleteUser(id);
    }
    
//    public String getAddress(int idUser) {
//    	return userRepository.
//    }
    public Long countUsers() {
        return userRepository.countActiveUsers();
    }
    
	public String lockUserAccount(int userId) {
		int rows = userRepository.lockUserAccount(userId);
		return rows > 0 ? "User account locked successfully!" : "Failed to lock user account!";
	}

    public Long countNewUsers() {
        LocalDateTime oneWeekAgo = LocalDateTime.now().minusWeeks(1);
        return userRepository.countNewUsers(oneWeekAgo);
    }
    
    public Long countUsersByRole(String roleId) {
        return userRepository.countByRole(roleId);
    }

	public String deactivateUserAccount(int userId) {
		int rows = userRepository.updateStatus(userId, 2); // Ngừng hoạt động (Status = 2)
		return rows > 0 ? "User account deactivated successfully!" : "Failed to deactivate user account!";
	}

	public String activateUserAccount(int userId) {
		int rows = userRepository.updateStatus(userId, 1); // Đang hoạt động (Status = 1)
		return rows > 0 ? "User account activated successfully!" : "Failed to activate user account!";
	}

	public String toggleUserAccountStatus(int userId) {
		userRepository.toggleStatus(userId); // Chuyển đổi giữa các trạng thái (1 -> 2 -> 3 -> 1)
		return "User status updated successfully!";
	}

	public List<User> searchBuyers(String keyword, int page, int size) {
		// Thêm dấu % vào keyword trước khi gọi phương thức
		String roleKeyword = "%" + "BUYER" + "%";
		List<User> buyers = userRepository.findByRolePaged(roleKeyword, keyword, page, size);
		return buyers;
	}

	// Search sellers with keyword
	public List<User> searchSellers(String keyword, int page, int size) {
		List<User> sellers = userRepository.findByRolePaged("%SELLER%", keyword, page, size);
		return sellers;
	}

}
