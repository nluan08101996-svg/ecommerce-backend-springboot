package projectSem4.com.service.admin;
import projectSem4.com.dto.*;
import projectSem4.com.model.repositories.AnalyticsRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
public class AnalyticsService {

    @Autowired
    private AnalyticsRepository analyticsRepository;

    /**
     * Get comprehensive analytics data for a date range
     */
    public AnalyticsDTO getAnalytics(LocalDate startDate, LocalDate endDate, String periodType) {
        AnalyticsDTO analytics = new AnalyticsDTO();
        
        // Overview Statistics
        analytics.setTotalRevenue(analyticsRepository.getTotalRevenue(startDate, endDate));
        analytics.setPlatformCommission(analyticsRepository.getPlatformCommission(startDate, endDate));
        analytics.setTotalOrders(analyticsRepository.getTotalOrders(startDate, endDate));
        analytics.setCompletedOrders(analyticsRepository.getCompletedOrders(startDate, endDate));
        analytics.setCancelledOrders(analyticsRepository.getCancelledOrders(startDate, endDate));
        analytics.setTotalUsers(analyticsRepository.getTotalUsers());
        analytics.setNewUsers(analyticsRepository.getNewUsers(startDate, endDate));
        analytics.setTotalShops(analyticsRepository.getTotalShops());
        analytics.setActiveShops(analyticsRepository.getActiveShops(startDate, endDate));
        
        // Revenue Chart Data based on period type
        analytics.setRevenueChartData(getRevenueChartByPeriod(startDate, endDate, periodType));
        
        // Top Performers
        analytics.setTopProducts(analyticsRepository.getTopProducts(startDate, endDate, 10));
        analytics.setTopShops(analyticsRepository.getTopShops(startDate, endDate, 10));
        analytics.setTopCategories(analyticsRepository.getTopCategories(startDate, endDate, 10));
        
        // Search Analytics
        analytics.setTopSearchKeywords(analyticsRepository.getTopSearchKeywords(startDate, endDate, 20));
        
        // User Growth
        analytics.setUserGrowthData(analyticsRepository.getUserGrowthByMonth(startDate, endDate));
        
        // Order Status Breakdown
        analytics.setOrderStatusBreakdown(analyticsRepository.getOrderStatusBreakdown(startDate, endDate));
        
        return analytics;
    }

    /**
     * Get revenue chart data based on period type
     */
    private List<RevenueChartData> getRevenueChartByPeriod(LocalDate startDate, LocalDate endDate, String periodType) {
        switch (periodType.toLowerCase()) {
            case "day":
                return analyticsRepository.getRevenueByDay(startDate, endDate);
            case "week":
                return analyticsRepository.getRevenueByWeek(startDate, endDate);
            case "month":
                return analyticsRepository.getRevenueByMonth(startDate, endDate);
            default:
                return analyticsRepository.getRevenueByDay(startDate, endDate);
        }
    }

    /**
     * Get predefined date ranges
     */
    public DateRange getDateRange(String rangeType) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate;
        
        switch (rangeType.toLowerCase()) {
            case "today":
                startDate = endDate;
                break;
            case "yesterday":
                startDate = endDate.minusDays(1);
                endDate = startDate;
                break;
            case "week":
                startDate = endDate.minusDays(6);
                break;
            case "month":
                startDate = endDate.minusMonths(1);
                break;
            case "quarter":
                startDate = endDate.minusMonths(3);
                break;
            case "year":
                startDate = endDate.minusYears(1);
                break;
            case "thismonth":
                startDate = endDate.with(TemporalAdjusters.firstDayOfMonth());
                break;
            case "lastmonth":
                startDate = endDate.minusMonths(1).with(TemporalAdjusters.firstDayOfMonth());
                endDate = startDate.with(TemporalAdjusters.lastDayOfMonth());
                break;
            default:
                startDate = endDate.minusDays(6); // Default to last 7 days
        }
        
        return new DateRange(startDate, endDate);
    }

    /**
     * Get top products for export
     */
    public List<TopProduct> getTopProductsForExport(LocalDate startDate, LocalDate endDate) {
        return analyticsRepository.getTopProducts(startDate, endDate, 100);
    }

    /**
     * Get top shops for export
     */
    public List<TopShop> getTopShopsForExport(LocalDate startDate, LocalDate endDate) {
        return analyticsRepository.getTopShops(startDate, endDate, 100);
    }

    /**
     * Calculate growth percentage
     */
    public Double calculateGrowth(LocalDate startDate, LocalDate endDate) {
        // Get current period revenue
        var currentRevenue = analyticsRepository.getTotalRevenue(startDate, endDate);
        
        // Calculate previous period
        long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
        LocalDate prevEndDate = startDate.minusDays(1);
        LocalDate prevStartDate = prevEndDate.minusDays(daysBetween);
        
        var previousRevenue = analyticsRepository.getTotalRevenue(prevStartDate, prevEndDate);
        
        if (previousRevenue.doubleValue() == 0) {
            return 0.0;
        }
        
        return ((currentRevenue.doubleValue() - previousRevenue.doubleValue()) 
                / previousRevenue.doubleValue()) * 100;
    }

    
}