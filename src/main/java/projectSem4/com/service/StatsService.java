package projectSem4.com.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import projectSem4.com.dto.OrderStatusDTO;
import projectSem4.com.dto.RevenueChartDTO;
import projectSem4.com.model.repositories.OrderRepository;

@Service
public class StatsService {
	 @Autowired
	    private OrderRepository orderRepository;
	    
	    public List<RevenueChartDTO> getRevenueChartData() {
	        List<Object[]> results = orderRepository.getRevenueByDayOfWeek();
	        
	        Map<Integer, String> dayNames = new HashMap<>();
	        dayNames.put(1, "CN");  // Sunday
	        dayNames.put(2, "T2");  // Monday
	        dayNames.put(3, "T3");  // Tuesday
	        dayNames.put(4, "T4");  // Wednesday
	        dayNames.put(5, "T5");  // Thursday
	        dayNames.put(6, "T6");  // Friday
	        dayNames.put(7, "T7");  // Saturday
	        
	        List<RevenueChartDTO> chartData = new ArrayList<>();
	        
	        for (Object[] row : results) {
	            Integer dayOfWeek = (Integer) row[0];
	            Double revenue = row[1] != null ? (Double) row[1] : 0.0;
	            
	            chartData.add(new RevenueChartDTO(
	                dayNames.getOrDefault(dayOfWeek, "N/A"),
	                revenue
	            ));
	        }
	        
	        return chartData;
	    }
	    
	    public List<RevenueChartDTO> getRevenueByMonth() {
	        List<Object[]> results = orderRepository.getRevenueByMonth();
	        
	        String[] monthNames = {"", "T1", "T2", "T3", "T4", "T5", "T6", 
	                               "T7", "T8", "T9", "T10", "T11", "T12"};
	        
	        List<RevenueChartDTO> chartData = new ArrayList<>();
	        
	        for (Object[] row : results) {
	            Integer month = (Integer) row[0];
	            Double revenue = row[1] != null ? (Double) row[1] : 0.0;
	            
	            if (month >= 1 && month <= 12) {
	                chartData.add(new RevenueChartDTO(
	                    monthNames[month],
	                    revenue
	                ));
	            }
	        }
	        
	        return chartData;
	    }
	    
	    public OrderStatusDTO getOrderStatusData() {
	        return new OrderStatusDTO(
	            orderRepository.countByStatus(1),  // pending
	            orderRepository.countByStatus(2),  // confirmed
	            orderRepository.countByStatus(3),  // shipping
	            orderRepository.countByStatus(4),  // completed
	            orderRepository.countByStatus(5)   // cancelled
	        );
	    }
}
