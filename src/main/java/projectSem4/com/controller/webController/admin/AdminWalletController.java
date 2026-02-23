package projectSem4.com.controller.webController.admin;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpServletRequest;
import projectSem4.com.service.WalletService;

@Controller
@RequestMapping("admin/wallets")
public class AdminWalletController {
	@Autowired
	private WalletService walletService;
	
	@GetMapping({"","/"})
	public String getMethodName(
            @RequestParam(name = "status", required = false) Integer status,
            @RequestParam(name = "ownerId", required = false) Integer ownerId,
            @RequestParam(name = "page", defaultValue = "1") Integer page,
            @RequestParam(name = "size", defaultValue = "10") Integer size,HttpServletRequest req, Model model) {
		if(status == null || status == -1) {
			status = null; 
		}
		if(ownerId == null || ownerId == -1) {
			ownerId = null;
		}
		
		var data = walletService.filterWalletsByAdmin(page, size, status, ownerId);
		model.addAllAttributes(data);
		return "admin/wallet/wallet_list";
	}
	
}
