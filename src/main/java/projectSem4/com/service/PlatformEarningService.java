package projectSem4.com.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import projectSem4.com.model.repositories.PlatformEarningRepository;

@Service
public class PlatformEarningService {
	@Autowired
	private PlatformEarningRepository pERepo;

	public Map<String , Object> getByShopFillter(Integer shopId, Date startDate, Date endDate, int pageIndex, int pageSize){
		if(shopId == null || shopId < 1) {
			return null;
		}
		return pERepo.findByShopIdAndDateRange(shopId, startDate, endDate, pageIndex, pageSize);
	}
	/**
     * Lấy tổng thu nhập ròng của shop trong khoảng thời gian
     */
    public BigDecimal getTotalShopNetIncome(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal total = pERepo.sumShopNetIncomeByShopAndDateRange(shopId, startDate, endDate);
        return total != null ? total : BigDecimal.ZERO;
    }
    public BigDecimal getTotalShopNetIncome(Integer shopId) {
    	BigDecimal total = pERepo.sumShopNetIncomeByShop(shopId);
    	return total != null ? total : BigDecimal.ZERO;
    }
    
    /**
     * Lấy tổng doanh thu gốc (BaseAmount) của shop
     */
    public BigDecimal getTotalBaseAmount(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal total = pERepo.sumBaseAmountByShopAndDateRange(shopId, startDate, endDate);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    /**
     * Lấy tổng hoa hồng platform đã trừ
     */
    public BigDecimal getTotalCommissionAmount(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal total = pERepo.sumCommissionAmountByShopAndDateRange(shopId, startDate, endDate);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    /**
     * Lấy tổng giảm giá từ shop
     */
    public BigDecimal getTotalShopDiscount(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal total = pERepo.sumDiscountShopByShopAndDateRange(shopId, startDate, endDate);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    /**
     * Lấy tổng số tiền đã hoàn trả
     */
    public BigDecimal getTotalRefundedAmount(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        BigDecimal total = pERepo.sumRefundedAmountByShopAndDateRange(shopId, startDate, endDate);
        return total != null ? total : BigDecimal.ZERO;
    }
    
    /**
     * Lấy số tiền đang chờ thanh toán (đơn hàng hoàn thành nhưng chưa rút)
     */
    public BigDecimal getPendingAmount(Integer shopId) {
        // Logic: lấy tổng từ các đơn hàng status = 5 (completed) mà chưa có trong lịch sử rút tiền
        // Có thể cần join với bảng Orders và Wallet
        return pERepo.sumPendingShopNetIncome(shopId);
    }
}
