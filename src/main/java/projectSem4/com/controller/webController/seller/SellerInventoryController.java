package projectSem4.com.controller.webController.seller;

import projectSem4.com.dto.ImportRequest;
import projectSem4.com.dto.InventoryStats;
import projectSem4.com.model.*;
import projectSem4.com.model.entities.InventoryLog;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.service.client.InventoryService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/seller/inventory")
public class SellerInventoryController {
	@Autowired
    private InventoryService inventoryService;

    @GetMapping
    public String inventory(@RequestParam(name = "tab", defaultValue = "overview") String tab,
                           @RequestParam(name = "logType", required = false) String logType,
                           @RequestParam(name = "search", required = false) String search,
                           @RequestParam(name = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
                           @RequestParam(name = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
                           Model model, HttpServletRequest request) {
    	HttpSession session = request.getSession(false);
    	if (session == null || session.getAttribute("shopId") == null) {
			return null;
		}
		var shopId = 0;
		try {
			shopId = (Integer) session.getAttribute("shopId");
		} catch (Exception e) {
			return null;
		}
        // Get shop ID from session (example: hardcoded for demo)
       
        // Get statistics
        InventoryStats stats = inventoryService.getInventoryStats(shopId);
        model.addAttribute("stats", stats);
        
        // Get all variants
        List<ProductVariant> variants = inventoryService.getAllVariants(shopId);
        model.addAttribute("variants", variants);
        
        // Get low stock alerts
        List<ProductVariant> lowStockAlerts = inventoryService.getLowStockVariants(shopId);
        model.addAttribute("lowStockAlerts", lowStockAlerts);
        
        // Get inventory logs with filters
        List<InventoryLog> logs = inventoryService.getInventoryLogs(shopId, logType, search, fromDate, toDate);
        model.addAttribute("logs", logs);
        
        // Add filter values
        model.addAttribute("activeTab", tab);
        model.addAttribute("filterLogType", logType != null ? logType : "ALL");
        model.addAttribute("searchTerm", search);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        
        return "seller/inventory/index";
    }

    @PostMapping("/import")
    @ResponseBody
    public String importStock(@RequestBody ImportRequest request, RedirectAttributes redirectAttributes, HttpServletRequest req) {
        try {
        	HttpSession session = req.getSession(false);
        	if (session == null || session.getAttribute("shopId") == null) {
    			return null;
    		}
    		var shopId = 0;
    		try {
    			shopId = (Integer) session.getAttribute("shopId");
    		} catch (Exception e) {
    			return null;
    		}

            inventoryService.importStock(shopId, request);
            return "success";
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }

    @PostMapping("/export")
    @ResponseBody
    public String exportStock(@RequestParam(name = "variantId") Long variantId, 
                             @RequestParam(name = "quantity") Integer quantity, 
                             @RequestParam(name = "orderId") String orderId) {
        try {
            inventoryService.exportStock(variantId, quantity, orderId);
            return "success";
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }
}
