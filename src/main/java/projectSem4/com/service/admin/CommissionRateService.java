package projectSem4.com.service.admin;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.model.entities.CommissionRateHistory;
import projectSem4.com.model.repositories.CommissionRateRepository;


@Service
public class CommissionRateService {
	@Autowired
	private CommissionRateRepository cRRepo;
	
	public BigDecimal getCurrentCommissionRate() {
	     return cRRepo.getCurrentRate();
	 }
	 
	 public List<CommissionRateHistory> getRateHistory() {
	     return cRRepo.getHistory();
	 }
	 
	 public CommissionRateHistory getActiveRate() {
	     return cRRepo.getActiveRate()
	         .orElse(null);
	 }
	 
	 @Transactional
	 public Map<String, Object> updateCommissionRate(BigDecimal newRate, String note) {
		 Map<String, Object> res = new HashMap<>();
		 Map<String, Object> err = new HashMap<>();
	     // Validation
		 
		 BigDecimal currentRate = cRRepo.getCurrentRate();
		 if (newRate.compareTo(BigDecimal.ZERO) < 0 ||
				 newRate.compareTo(new BigDecimal("100")) > 0) {
				     err.put("Rate", "The commission rate must be between 0-100%");
				 } else {

				     if (currentRate.compareTo(newRate) == 0) {
				         err.put("Rate", "The new rate must be different from the current rate");
				     }
				 }

				 if (note == null || note.trim().isEmpty()) {
				     err.put("Note", "Please enter the reason for the change");
				 } else if (note.trim().length() > 500){
				     err.put("Note", "The note must not exceed 500 characters");
				 }
	     if(!err.isEmpty()) {
	    	 res.put("success", false);
	    	 res.put("err", err);
	     }
	     
	     
	     boolean success = cRRepo.updateRate(newRate, note);
	     
	     if (success) {
	    	    String message = String.format(
	    	        "Commission rate has been updated from %.2f%% to %.2f%%",
	    	        currentRate, newRate
	    	    );
	    	    res.put("success", true);
	    	    res.put("message", message);

	    	} else {
	    	    res.put("success", false);
	    	    res.put("message", "An error occurred while updating");

	    	}
	     return res;
	 }
}
