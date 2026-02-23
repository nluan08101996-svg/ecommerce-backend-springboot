package projectSem4.com.controller.webController.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import projectSem4.com.model.entities.CommissionRateHistory;
import projectSem4.com.service.admin.CommissionRateService;



@Controller
@RequestMapping("admin/commission")
public class AdminCommissionController {
	@Autowired
	private CommissionRateService cRService;
	
	@GetMapping({"","/"})
	 public String showCommissionPage(Model model) {
	     model.addAttribute("currentRate", cRService.getCurrentCommissionRate());
	     model.addAttribute("activeRate", cRService.getActiveRate());
	     model.addAttribute("history", cRService.getRateHistory());
	     return "admin/commission/index";
	 }
	 
	 @PostMapping("/update")
	 @ResponseBody
	 public ResponseEntity<?> updateRate(@ModelAttribute CommissionRateHistory commis,
	         Model model) {
	     
	     
	     var result = cRService.updateCommissionRate(commis.getRate(), commis.getNote());
	     return ResponseEntity.ok(result);
	 }
}




