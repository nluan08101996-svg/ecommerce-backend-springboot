package projectSem4.com.controller.apiController.client;

import java.text.Normalizer;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.ProductImage;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.model.repositories.ProductImageRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.client.ReviewService;
import projectSem4.com.service.client.WishlistItemService;


@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private ProductImageRepository productImageRepository;

    @Autowired
    private FlashSaleItemService flashSaleItemService;

    @Autowired
    private ReviewService reviewService;
    
    @Autowired
    private WishlistItemService wIService;

    @Autowired
    private ShopService shopService;

    private static final Set<String> COLOR_KEYS_NORM = Set.of("color", "mau", "mausac");
    private static final Set<String> SIZE_KEYS_NORM = Set.of("size", "kichco", "kichthuoc");

    // ============ API =============
    @GetMapping("/{productId}")
    public ResponseEntity<?> getProductDetails(@PathVariable("productId") Integer productId, 
    		@RequestParam(name = "userId", required = false) Integer userId) {

        // --- Lấy sản phẩm
        Product p = productRepository.findById(productId);
        if (p == null) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Product not found"
            ));
        }

        // --- Biến thể & ảnh
        List<ProductVariant> variants = productVariantRepository.findByProductId(productId.longValue());
        List<ProductImage> images = productImageRepository.findByProductId(productId);

        // --- Flash sale (có thể null)
        FlashSaleForProductDTO flashSale = null;
        try {
            flashSale = flashSaleItemService.getActiveFlashSaleByProductId(productId);
        } catch (Exception ignored) {}

        // --- Rút Color/Size & thuộc tính
        LinkedHashSet<String> colorValues = new LinkedHashSet<>();
        LinkedHashSet<String> sizeValues = new LinkedHashSet<>();
        Map<Long, List<Map.Entry<String, String>>> variantAttrs = new LinkedHashMap<>();

        for (ProductVariant v : variants) {
            String raw = v.getVarianName();
            if (raw == null || raw.isBlank()) continue;

            Map<String, String> attrs = safeParseVariantName(raw);
            if (attrs.isEmpty()) continue;

            List<Map.Entry<String, String>> pairs = attrs.entrySet().stream()
                    .map(e -> new AbstractMap.SimpleEntry<>(e.getKey(), e.getValue()))
                    .collect(Collectors.toList());
            variantAttrs.put(v.getVariantId(), pairs);

            for (Map.Entry<String, String> e : attrs.entrySet()) {
                String keyNorm = normalizeKey(e.getKey());
                String val = e.getValue() == null ? "" : e.getValue().trim();
                if (val.isEmpty()) continue;

                if (COLOR_KEYS_NORM.contains(keyNorm)) colorValues.add(val);
                else if (SIZE_KEYS_NORM.contains(keyNorm)) sizeValues.add(val);
            }
        }

        // --- Reviews
        Map<String, Object> rv = reviewService.getByProduct(productId, 1, 6);

        // --- Shop info
        ShopView shop = null;
        Integer productCount = null;

        try {
            shop = shopService.getShopById(p.getShopId());
            if (shop != null) {
                productCount = productRepository.countByShopId(shop.getShopId());
            }
        } catch (Exception ignored) {}
        
        Map<String, Object> response = new LinkedHashMap<>();
        if(userId != null || userId == 0) {
        	var isWishlist = wIService.exists(userId, productId);
        	response.put("isWishlist", isWishlist);
        } else {
        	response.put("isWishlist", false);
        }
        

        // --- Trả JSON
        
        response.put("success", true);
        response.put("product", p);
        response.put("variants", variants);
        response.put("images", images);
        response.put("colors", colorValues);
        response.put("sizes", sizeValues);
        response.put("variantAttributes", variantAttrs);
        response.put("flashSale", flashSale);
        response.put("reviews", rv);
        response.put("shop", shop);
        response.put("shopProductCount", productCount);

        return ResponseEntity.ok(response);
    }
    
 // =================== Helpers ===================
 	private static String normalizeKey(String s) {
 		if (s == null) return "";
 		String t = s.trim().toLowerCase(Locale.ROOT);
 		t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
 		t = t.replaceAll("\\s+", "");
 		return t;
 	}

 	/** Parse varianName: JSON hoặc "Color: Red | Size: M" */
 	private Map<String, String> safeParseVariantName(String raw) {
 		LinkedHashMap<String, String> manual = new LinkedHashMap<>();
 		String[] parts = raw.split("\\s*[|;/,]\\s*");
 		for (String part : parts) {
 			if (part.isBlank()) continue;
 			String[] kv = part.split("\\s*[:=]\\s*", 2);
 			String k = kv[0].trim();
 			String v = kv.length > 1 ? kv[1].trim() : "";
 			if (!k.isEmpty()) manual.put(k, v);
 		}
 		return manual;
 	}
}