package projectSem4.com.controller.apiController.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.Product;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.client.HomeService;

@RestController
@RequestMapping("/api/client/flashsales")
public class FlashSaleClientApiController {

    @Autowired
    private FlashSaleItemService flashSaleItemService;

    @Autowired
    private HomeService homeService;

    @GetMapping({"", "/"})
    public ResponseEntity<?> listFlashSales(
            @RequestParam(name = "page",defaultValue = "1") int page,
            @RequestParam(name = "size",defaultValue = "24") int size,
            @RequestParam(name = "sortBy",defaultValue = "ending") String sortBy,
            @RequestParam(name = "status",defaultValue = "ONGOING") String status,
            @RequestParam(name = "q",required = false) String q,
            HttpServletRequest req) {

        Integer currentShopId = getCurrentShopId(req);

        // 1) Lấy productIds theo filter
        List<Integer> ids =
                flashSaleItemService.clientListProductIds(page, size, sortBy, status, q);

        int total =
                flashSaleItemService.clientCountProductIds(status, q);

        // 2) Load product theo đúng thứ tự
        List<Product> productsRaw =
                homeService.findProductsByIdsKeepOrder(ids);

        // 3) Lọc sản phẩm của shop đang login
        List<Product> products =
                filterOutShopProducts(productsRaw, currentShopId);

        // 4) Giá gốc (min variant)
        Map<Integer, Double> basePriceMap =
                homeService.buildMinPriceMap(products, List.of(), List.of(), List.of());

        // 5) Giá hiển thị + flash sale map
        Map<Integer, Double> priceMap = new HashMap<>(basePriceMap);
        Map<Integer, FlashSaleForProductDTO> flashSaleMap = new HashMap<>();

        for (Product p : products) {
            if (p == null || p.getProductId() == null) continue;

            Integer pid = p.getProductId();
            FlashSaleForProductDTO dto =
                    flashSaleItemService.getActiveFlashSaleByProductId(pid);

            if (dto != null) {
                if (basePriceMap.containsKey(pid)) {
                    dto.setBasePrice(basePriceMap.get(pid));
                }
                flashSaleMap.put(pid, dto);

                if (dto.getSalePrice() != null) {
                    priceMap.put(pid, dto.getSalePrice());
                }
            }
        }

        int totalPages = Math.max(1, (int) Math.ceil(total / (double) size));

        // ===== Response JSON =====
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("page", page);
        response.put("size", size);
        response.put("totalPages", totalPages);
        response.put("totalItems", total);
        response.put("sortBy", sortBy);
        response.put("status", status);
        response.put("q", q);

        response.put("products", products);
        response.put("basePriceMap", basePriceMap);
        response.put("priceMap", priceMap);
        response.put("flashSaleMap", flashSaleMap);

        return ResponseEntity.ok(response);
    }

    // ===================== Helpers =====================

    private Integer getCurrentShopId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return null;

        Object v = session.getAttribute("shopId");
        if (v instanceof Integer) return (Integer) v;
        if (v instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private List<Product> filterOutShopProducts(List<Product> list, Integer shopIdToHide) {
        if (list == null) return List.of();
        if (shopIdToHide == null) return list;

        return list.stream()
                .filter(Objects::nonNull)
                .filter(p -> p.getShopId() == null || !shopIdToHide.equals(p.getShopId()))
                .collect(Collectors.toList());
    }
}
