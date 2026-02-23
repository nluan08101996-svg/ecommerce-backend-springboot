package projectSem4.com.controller.webController.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.http.HttpServletRequest;
import projectSem4.com.service.StatsService;
import projectSem4.com.service.admin.ProductService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.admin.UserService;
import projectSem4.com.service.client.OrderService;

@Controller
@RequestMapping("admin/dashboard")
public class AdminDashboardController {
	@Autowired
    private OrderService orderService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private ShopService shopService;
    
    @Autowired
    private ProductService productService;
//    
//    @Autowired
//    private ComplaintService complaintService;
    
    @Autowired
    private StatsService statsService;
    
    @GetMapping({"/" , ""})
    public String dashboard(Model model, HttpServletRequest req) {
        try { 
        	var userId = (Integer) req.getAttribute("userId");
        	var admin = userService.getUserById(userId);
        	if(admin.getRoleId().contains("ADMIN")) {
        		var session = req.getSession(false);
        		if(session == null) {
        			session = req.getSession(true);
        		}
        		session.setAttribute("USERNAME", admin.getFullName());
        		session.setAttribute("EMAIL", admin.getEmail());
        	}
        	
            // Statistics
            model.addAttribute("totalRevenue", orderService.getTotalRevenue());
            model.addAttribute("revenueGrowth", orderService.getRevenueGrowth());
            model.addAttribute("totalOrders", orderService.countOrders());
            model.addAttribute("pendingOrders", orderService.countPendingOrders());
            model.addAttribute("totalUsers", userService.countUsers());
            model.addAttribute("newUsers", userService.countNewUsers());
            model.addAttribute("totalShops", shopService.countShops());
            model.addAttribute("activeShops", shopService.countActiveShops());
            
            // Charts data
            model.addAttribute("revenueChartData", statsService.getRevenueChartData());
            model.addAttribute("orderStatusData", statsService.getOrderStatusData());
            
            // Tables
            model.addAttribute("recentOrders", orderService.getRecentOrders(10));
            model.addAttribute("topProducts", productService.getTopSellingProducts(5));
            
            // Quick stats
//            model.addAttribute("complaintsCount", complaintService.countPending());
            
        } catch (Exception e) {
            // Log error
            e.printStackTrace();
            model.addAttribute("error", "Có lỗi xảy ra khi tải dữ liệu dashboard");
        }
        
        return "admin/dashboard/index";
    }
}
