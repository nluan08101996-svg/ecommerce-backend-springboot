package projectSem4.com.controller.webController.seller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;


import jakarta.servlet.http.HttpServletRequest;
import projectSem4.com.dto.ProductSalesDTO;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.entities.Review;
import projectSem4.com.model.modelViews.OrderView;
import projectSem4.com.service.PlatformEarningService;
import projectSem4.com.service.admin.ProductService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.client.OrderService;
import projectSem4.com.service.client.ReviewService;


@Controller
@RequestMapping("seller/dashboard")
public class DashboardController {
	@Autowired private ShopService shopService;
	@Autowired private OrderService orderService;
	@Autowired private PlatformEarningService earningsService;
	@Autowired private ReviewService reviewService;
	@Autowired private ProductService productService;
//	@Autowired private ProductVariant
	
	
	@GetMapping({"","/"})
	public String index(HttpServletRequest req, Model model) {
		var userId = (Integer) req.getAttribute("userId");
		var shop = shopService.getShopByIdUsr(userId);
		if(shop != null) {
			model.addAttribute("shop", shop);
		}
		// Thời gian: tháng hiện tại
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime endOfMonth = LocalDateTime.now().withDayOfMonth(
            LocalDateTime.now().toLocalDate().lengthOfMonth()).withHour(23).withMinute(59).withSecond(59);
        
        // Thời gian: tháng trước
        LocalDateTime startOfLastMonth = startOfMonth.minusMonths(1);
        LocalDateTime endOfLastMonth = startOfMonth.minusSeconds(1);
        
        // === 1. THỐNG KÊ TỔNG QUAN ===
        
        // Doanh thu tháng này
        BigDecimal totalRevenue = earningsService.getTotalShopNetIncome(shop.getShopId(), startOfMonth, endOfMonth);
        
        // Doanh thu tháng trước
        BigDecimal lastMonthRevenue = earningsService.getTotalShopNetIncome(shop.getShopId(), startOfLastMonth, endOfLastMonth);
        
        // Tính % tăng trưởng doanh thu
        double revenueGrowth = calculateGrowthPercentage(totalRevenue, lastMonthRevenue);
        
        // Số đơn hàng tháng này
        int totalOrders = orderService.countOrdersByShopAndDateRange(shop.getShopId(), startOfMonth, endOfMonth);
        
        // Số đơn hàng tháng trước
        int lastMonthOrders = orderService.countOrdersByShopAndDateRange(shop.getShopId(), startOfLastMonth, endOfLastMonth);
        
        // Tính % tăng trưởng đơn hàng
        double orderGrowth = calculateGrowthPercentage(totalOrders, lastMonthOrders);
        
        // Tổng số sản phẩm
        int totalProducts = productService.countProductsByShop(shop.getShopId());
        
        // Số sản phẩm đang hoạt động
        int activeProducts = productService.countActiveProductsByShop(shop.getShopId());
        
        // Đánh giá shop
        Double ratingValue = shop.getRating();
        double rating = ratingValue != null ? ratingValue : 0.0;
        int totalReviews = reviewService.countReviewsByShop(shop.getShopId());
        
        // === 2. BIỂU ĐỒ DOANH THU 7 NGÀY ===
        
        List<BigDecimal> revenueChartData = new ArrayList<>();
        List<String> revenueChartLabels = new ArrayList<>();
        
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            LocalDateTime startOfDay = date.atStartOfDay();
            LocalDateTime endOfDay = date.atTime(23, 59, 59);
            
            BigDecimal dayRevenue = earningsService.getTotalShopNetIncome(shop.getShopId(), startOfDay, endOfDay);
            revenueChartData.add(dayRevenue);
            
            // Format: "T2", "T3", ...
            String dayLabel = getDayLabel(date);
            revenueChartLabels.add(dayLabel);
        }
        
        // === 3. BIỂU ĐỒ TRẠNG THÁI ĐƠN HÀNG ===
        
        List<Integer> orderStatusData = new ArrayList<>();
        // Status: 1-Pending, 2-Confirmed, 3-Shipping, 4-Completed
        orderStatusData.add(orderService.countOrdersByShopAndStatus(shop.getShopId(), 1)); // Chờ xác nhận
        orderStatusData.add(orderService.countOrdersByShopAndStatus(shop.getShopId(), 2)); // Đã xác nhận
        orderStatusData.add(orderService.countOrdersByShopAndStatus(shop.getShopId(), 3)); // Đang giao
        orderStatusData.add(orderService.countOrdersByShopAndStatus(shop.getShopId(), 5)); // Hoàn thành
        
        // === 4. ĐƠN HÀNG GẦN ĐÂY ===
        
        List<OrderView> recentOrders = orderService.getRecentOrdersByShop(shop.getShopId(), 10);
        
        // === 5. SẢN PHẨM BÁN CHẠY ===
        
//        List<ProductSalesDTO> topProducts = productService.getTopSellingProducts(shop.getShopId(), 5);
        
        // === 6. THÔNG BÁO QUAN TRỌNG ===
        
        // Đơn hàng cần xử lý
        int pendingOrders = orderService.countOrdersByShopAndStatus(shop.getShopId(), 1);
        
        // Sản phẩm sắp hết hàng
//        int lowStockProducts = productService.countLowStockProducts(shop.getShopId(), 10);
        
        // Đánh giá chưa phản hồi
        int pendingReviews = reviewService.countPendingReviewsByShop(shop.getShopId());
        
        // === ADD TO MODEL ===
        
        
        // Statistics
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("revenueGrowth", String.format("%.1f", revenueGrowth));
        model.addAttribute("totalOrders", totalOrders);
        model.addAttribute("orderGrowth", String.format("%.1f", orderGrowth));
        model.addAttribute("totalProducts", totalProducts);
        model.addAttribute("activeProducts", activeProducts);
        model.addAttribute("rating", rating);
        model.addAttribute("totalReviews", totalReviews);
        
        // Charts
        model.addAttribute("revenueChartData", revenueChartData);
        model.addAttribute("revenueChartLabels", revenueChartLabels);
        model.addAttribute("orderStatusData", orderStatusData);
        
        // Recent orders
        model.addAttribute("recentOrders", recentOrders);
        
        // Top products
//        model.addAttribute("topProducts", topProducts);
        
        // Notifications
        model.addAttribute("pendingOrders", pendingOrders);
//        model.addAttribute("lowStockProducts", lowStockProducts);
        model.addAttribute("pendingReviews", pendingReviews);
		
		
		return "seller/dashboard/index";
	}
	
	/**
     * Tính phần trăm tăng trưởng
     */
    private double calculateGrowthPercentage(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return current != null && current.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;
        }
        if (current == null) {
            return -100.0;
        }
        
        BigDecimal growth = current.subtract(previous)
                                   .divide(previous, 4, BigDecimal.ROUND_HALF_UP)
                                   .multiply(new BigDecimal("100"));
        return growth.doubleValue();
    }
	/**
     * Tính phần trăm tăng trưởng cho số nguyên
     */
    private double calculateGrowthPercentage(int current, int previous) {
        if (previous == 0) {
            return current > 0 ? 100.0 : 0.0;
        }
        return ((current - previous) * 100.0) / previous;
    }
    
    /**
     * Lấy label ngày trong tuần
     */
    private String getDayLabel(LocalDate date) {
        switch (date.getDayOfWeek()) {
            case MONDAY: return "T2";
            case TUESDAY: return "T3";
            case WEDNESDAY: return "T4";
            case THURSDAY: return "T5";
            case FRIDAY: return "T6";
            case SATURDAY: return "T7";
            case SUNDAY: return "CN";
            default: return "";
        }
    }
}
