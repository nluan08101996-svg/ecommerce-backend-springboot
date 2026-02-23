package projectSem4.com.service.client;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import projectSem4.com.dto.ImportRequest;
import projectSem4.com.dto.InventoryStats;
import projectSem4.com.model.entities.InventoryLog;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.repositories.InventoryLogRepository;

@Service
public class InventoryService {

	@Autowired
	private InventoryLogRepository iLRepo;

	// ===== Messages (can be moved to i18n later) =====
	private static final String MSG_NOT_SOLD = "The product is no longer sold in the store.";
	private static final String MSG_OUT_OF_STOCK = "The product is out of stock.";
	private static final String MSG_ONLY_LEFT = "Only %d items are left. Do you want to buy this quantity?";
	private static final String MSG_AVAILABLE = "In stock";

	/**
	 * Check inventory stock for a product variant.
	 *
	 * @param variantId   product variant ID
	 * @param requiredQty requested quantity
	 * @return Map { success(boolean), message(String), availableQty(int, optional)
	 *         }
	 */
	public Map<String, Object> checkStock(int variantId, int requiredQty) {
		Map<String, Object> response = new HashMap<>();

		// Get current remaining stock (0 if no inventory log exists)
		int remaining = 0;
		try {
			remaining = iLRepo.getStock(variantId);
		} catch (Exception ignored) {
			remaining = 0;
		}

		// If you want to treat "no inventory log" as "not sold anymore":
		// if (iLRepo.findLatestByVariantId(variantId) == null) {
		// response.put("success", false);
		// response.put("message", MSG_NOT_SOLD);
		// return response;
		// }

		if (remaining <= 0) {
			response.put("success", false);
			response.put("message", MSG_OUT_OF_STOCK);
			response.put("availableQty", 0);
			return response;
		}

		if (remaining < requiredQty) {
			response.put("success", false);
			response.put("message", String.format(MSG_ONLY_LEFT, remaining));
			response.put("availableQty", remaining);
			return response;
		}

		response.put("success", true);
		response.put("message", MSG_AVAILABLE);
		response.put("availableQty", remaining);
		return response;
	}

	/**
	 * Get current stock quantity for a product variant.
	 */
	public int getStock(int variantId) {
        try {
        	return iLRepo.getStock(variantId);
        } catch (Exception ignored) {
            return 0;
        }
	}

	/**
	 * Add an inventory log entry.
	 */
	public int addLog(InventoryLog inven) {
		return iLRepo.addLog(inven);
	}

	/**
	 * Get the latest inventory log (remaining stock) for a product variant.
	 */
	public InventoryLog getRemaining(int variantId) {
		return iLRepo.findLatestByVariantId(variantId);
	}

	// ===== Optional: use DTO instead of Map for type safety =====
	public StockCheckResult checkStockTyped(int variantId, int requiredQty) {
		Map<String, Object> m = checkStock(variantId, requiredQty);
		boolean success = Boolean.TRUE.equals(m.get("success"));
		int available = (m.get("availableQty") instanceof Number n) ? n.intValue() : 0;
		String message = String.valueOf(m.getOrDefault("message", ""));
		return new StockCheckResult(success, message, available);
	}

	public static class StockCheckResult {
		public final boolean success;
		public final String message;
		public final int availableQty;

		public StockCheckResult(boolean success, String message, int availableQty) {
			this.success = success;
			this.message = message;
			this.availableQty = availableQty;
		}
	}
	public int getSoldQty(Long variantId) {
        return iLRepo.getSoldQty(variantId);
    }
	
	public List<ProductVariant> getAllVariants(Integer shopId) {
        List<ProductVariant> variants = iLRepo.getAllVariants(shopId);
        
        // Set stock status
        variants.forEach(variant -> {
            if (variant.getStockQuantity() == 0) {
                variant.setStockStatus("OUT_OF_STOCK");
            } else if (variant.getStockQuantity() <= 5) {
                variant.setStockStatus("LOW_STOCK");
            } else {
                variant.setStockStatus("IN_STOCK");
            }
        });
        
        return variants;
    }

    public ProductVariant getVariantById(Integer variantId) {
        return iLRepo.getVariantById(variantId);
    }

    public List<ProductVariant> getLowStockVariants(Integer shopId) {
        return iLRepo.getLowStockVariants(shopId);
    }

    public InventoryStats getInventoryStats(Integer shopId) {
        return iLRepo.getInventoryStats(shopId);
    }

    public List<InventoryLog> getInventoryLogs(Integer shopId, String logType, 
                                                String searchTerm, LocalDateTime fromDate, 
                                                LocalDateTime toDate) {
        return iLRepo.getInventoryLogs(shopId, logType, searchTerm, fromDate, toDate);
    }

    @Transactional
    public void importStock(Integer shopId, ImportRequest request) {

        
        // Update stock quantity
        iLRepo.updateStockQuantity(request.getVariantId(), request.getQuantity());
        
        // Create inventory log
        InventoryLog log = new InventoryLog();
        		log.setVariantId(request.getVariantId());
        		log.setLogType("IMPORT");
        		log.setQuantity(request.getQuantity());
        		log.setUnitCost(request.getUnitCost());
        		log.setRemaining(request.getQuantity());
        		log.setRefImportId(generateImportId());
        		log.setCreatedAt(LocalDateTime.now());
     
        
        iLRepo.insertInventoryLog(log);
    }

    @Transactional
    public void exportStock(Long variantId, Integer quantity, String orderId) {
        // Get current stock
        Integer currentStock = iLRepo.getCurrentStock(variantId);
        
        if (currentStock < quantity) {
            throw new RuntimeException("Insufficient stock");
        }
        
        // Update stock quantity (negative)
        iLRepo.updateStockQuantity(variantId, -quantity);
        
        // Create inventory log
        InventoryLog log = new InventoryLog();
        log.setVariantId(variantId);
        log.setLogType("EXPORT");
        log.setQuantity(quantity);
        log.setRemaining(currentStock - quantity);
        log.setRefOrderId(orderId);
        log.setCreatedAt(LocalDateTime.now());
                    
        iLRepo.insertInventoryLog(log);
    }

    @Transactional
    public void reserveStock(Long variantId, Integer quantity, String orderId) {
        // Similar to export but with RESERVE type
        Integer currentStock = iLRepo.getCurrentStock(variantId);
        
        if (currentStock < quantity) {
            throw new RuntimeException("Insufficient stock");
        }
        
        iLRepo.updateStockQuantity(variantId, -quantity);
        
        InventoryLog log = new InventoryLog();
        log.setVariantId(variantId);
        log.setLogType("RESERVE");
        log.setQuantity(quantity);
        log.setRemaining(currentStock - quantity);
        log.setRefOrderId(orderId);
        log.setCreatedAt(LocalDateTime.now());
                    
        iLRepo.insertInventoryLog(log);
    }

    @Transactional
    public void returnStock(Long variantId, Integer quantity, String orderId) {
        Integer currentStock = iLRepo.getCurrentStock(variantId);
        
        iLRepo.updateStockQuantity(variantId, quantity);
        
        InventoryLog log = new InventoryLog();
        log.setVariantId(variantId);
        log.setLogType("RETURN");
        log.setQuantity(quantity);
        log.setRemaining(currentStock + quantity);
        log.setRefOrderId(orderId);
        log.setCreatedAt(LocalDateTime.now());
        
        iLRepo.insertInventoryLog(log);
    }

    @Transactional
    public void cancelReservation(Long variantId, Integer quantity, String orderId) {
        Integer currentStock = iLRepo.getCurrentStock(variantId);
        
        iLRepo.updateStockQuantity(variantId, quantity);
        InventoryLog log = new InventoryLog();
        log.setVariantId(variantId);
        log.setLogType("CANCEL");
        log.setQuantity(quantity);
        log.setRemaining(currentStock + quantity);
        log.setRefOrderId(orderId);
        log.setCreatedAt(LocalDateTime.now());
        
        iLRepo.insertInventoryLog(log);
    }

    private Integer generateImportId() {
        // Generate unique import ID
        return (int) (System.currentTimeMillis() / 1000);
    }
	
}
