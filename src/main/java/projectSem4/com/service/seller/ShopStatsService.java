package projectSem4.com.service.seller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.model.entities.ShopStat;
import projectSem4.com.model.repositories.ShopstatRepository;

@Service
@Transactional
public class ShopStatsService {
	@Autowired
    private ShopstatRepository statsRepository;
    
    /**
     * Lấy thống kê theo tháng
     */
    public ShopStat getMonthlyStats(Integer shopId, int year, int month) {
        return statsRepository.findMonthlyStat(shopId, year, month);
    }
    
    /**
     * Lấy thống kê theo tuần
     */
    public ShopStat getWeeklyStats(Integer shopId, int year, int week) {
        return statsRepository.findWeeklyStat(shopId, year, week);
    }
    /**
     * Lấy thống kê theo nam
     */
    public ShopStat getYearlyStats(Integer shopId, int year, int week) {
    	return statsRepository.findYearlyStat(shopId, year);
    }
    
    /**
     * Lấy danh sách thống kê theo khoảng thời gian
     */
    public List<ShopStat> getStatsByDateRange(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        return statsRepository.findByDateRange(shopId, startDate, endDate);
    }
}
