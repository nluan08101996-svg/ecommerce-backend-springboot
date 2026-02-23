package projectSem4.com.service.admin;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import projectSem4.com.config.WebConfig;
import projectSem4.com.dto.ProductSalesDTO;
import projectSem4.com.dto.TopProductDTO;
import projectSem4.com.model.entities.Category;
import projectSem4.com.model.entities.InventoryLog;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.entities.Shop;
import projectSem4.com.model.repositories.CategoryRepository;
import projectSem4.com.model.repositories.OrderItemRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.model.repositories.ShopRepository;
import projectSem4.com.model.utils.MyValidate;
import projectSem4.com.service.client.InventoryService;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final WebConfig webConfig;

	private final InventoryService inventoryService;

	private static final String UPLOAD_DIR = "C:/data/uploads/";
	private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024; // 5MB
	private static final ObjectMapper MAPPER = new ObjectMapper();

	@Autowired
	private ProductRepository productRepository;
	@Autowired
	private CategoryRepository categoryRepository;
	@Autowired
	private ShopRepository shopRepository;
	@Autowired
	private ProductVariantRepository productVariantRepository;
	@Autowired
	private OrderItemRepository orderItemRepository;

	public ProductService(InventoryService inventoryService, WebConfig webConfig) {
		this.inventoryService = inventoryService;
		this.webConfig = webConfig;
	}

	// ---------- helpers ----------
    public String safeShopName(Integer shopId) {
        if (shopId == null) return "platform";
		String name = shopRepository.getShopNameById(shopId);
        return (name == null || name.isBlank()) ? "platform" : name;
	}

    public String trimOrNull(String s) {
        if (s == null) return null;
		String t = s.trim();
		return t.isEmpty() ? null : t;
	}

	// =================== READ ===================

	public List<Product> findAllProductsWithNames() {
		List<Product> products = productRepository.findAll();
		for (Product p : products) {
			p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
			p.setShopName(safeShopName(p.getShopId()));
		}
		return products;
	}

	public List<Shop> getAllShops() {
		return shopRepository.findAllShops();
	}

	public List<Category> getAllCategories() {
		return categoryRepository.findAll();
	}

	// =================== CREATE PRODUCT (JSON) ===================

	public Map<String, Object> createProductJson(ProductCreateRequest req) {
		Map<String, Object> res = new HashMap<>();

        req.setProductName(trimOrNull(req.getProductName()));
        req.setDescription(trimOrNull(req.getDescription()));

        Integer safeShopId = (req.getShopId() != null && req.getShopId() > 0) ? req.getShopId() : null; // null=platform

		MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();
        MyValidate.validateProductBasic(req.getProductName(), req.getCategoryId(), safeShopId, req.getStatus(), errs);

		if (errs.hasErrors()) {
			res.put("ok", false);
			res.put("message", errs.firstMessage());
			res.put("errors", errs.all());
			return res;
		}

        // check duplicate name in same shop (including platform)
        try {
            boolean dupName = productRepository.existsNameInShopExceptId(safeShopId, req.getProductName(), null);
            if (dupName) {
                return Map.of("ok", false, "message", "Product name already exists in " + safeShopName(safeShopId) + ".");
            }
        } catch (Exception e) {
            return Map.of("ok", false, "message", "Duplicate name check failed: " + e.getMessage());
        }

		try {
			Product p = new Product();
            p.setCategoryId(req.getCategoryId());
			p.setShopId(safeShopId);
            p.setProductName(req.getProductName());
            p.setDescription(req.getDescription());
            p.setProductOption(req.getProductOption());
            p.setStatus(req.getStatus() == null ? 1 : req.getStatus());
			p.setCreatedAt(LocalDateTime.now());
			p.setUpdatedAt(LocalDateTime.now());

			Integer productId = productRepository.createProductReturningId(p);
			if (productId == null) {
                return Map.of("ok", false, "message", "Could not retrieve ProductID after creation.");
            }

            return Map.of("ok", true, "productId", productId);

        } catch (Exception e) {
            return Map.of("ok", false, "message", "Create product failed: " + e.getMessage());
		}
	}

	// =================== PRODUCT IMAGE ===================

	public Map<String, Object> uploadProductImage(Integer productId, MultipartFile file) {
		Map<String, Object> res = new HashMap<>();
		try {
			String err = MyValidate.validateImageFile(file, MAX_IMAGE_BYTES);
			if (err != null) {
				res.put("ok", false);
				res.put("message", err);
				return res;
			}

			String savedName = saveFile(file);

			int rows = productRepository.updateProductImage(productId, savedName);
			if (rows <= 0) {
				res.put("ok", false);
                res.put("message", "Failed to update product image.");
				return res;
			}

			res.put("ok", true);
			res.put("image", savedName);
			return res;

		} catch (Exception e) {
			res.put("ok", false);
            res.put("message", "Image upload failed: " + e.getMessage());
			return res;
		}
	}

	// =================== CREATE 1 VARIANT ===================

	@Transactional
    public Map<String, Object> createSingleVariantForProduct(
            Integer productId,
            String variantName,
            String sku,
            String priceStr,
            String qtyStr,
            MultipartFile variantImage,
            Integer logType,
            String unitCostStr,
            Integer refOrderId
    ) {
        Map<String, Object> res = new HashMap<>();
        String savedVariantImage = null;

        try {
            if (productId == null || productId <= 0) {
                return Map.of("ok", false, "message", "Missing productId.");
            }

            Product p = productRepository.findById(productId);
            if (p == null) {
                return Map.of("ok", false, "message", "Product not found.");
            }

			String vName = trimOrNull(variantName);
			String vSku = MyValidate.normalizeSku(sku);

            if (vName == null) return Map.of("ok", false, "message", "Please enter variant name.");
            if (MyValidate.isBlank(vSku)) return Map.of("ok", false, "message", "Please enter SKU.");

			Double vPrice = MyValidate.parseDoubleSafe(priceStr);
			Integer vQty = MyValidate.parseIntSafe(qtyStr);

            if (priceStr == null || priceStr.trim().isEmpty()) return Map.of("ok", false, "message", "Please enter price.");
            if (vPrice == null) return Map.of("ok", false, "message", "Invalid price (numbers only).");
            if (vPrice < 0) return Map.of("ok", false, "message", "Price must be >= 0.");

            if (qtyStr == null || qtyStr.trim().isEmpty()) return Map.of("ok", false, "message", "Please enter quantity.");
            if (vQty == null) return Map.of("ok", false, "message", "Invalid quantity (integer only).");
            if (vQty < 0) return Map.of("ok", false, "message", "Quantity must be >= 0.");

				boolean dup = productVariantRepository.existsSKUInProduct(productId.longValue(), vSku, null);
            if (dup) return Map.of("ok", false, "message", "SKU already exists in this product.");

            // logType mapping
            int code = (logType == null) ? 1 : logType;
            String dbLogType;
            switch (code) {
                case 1 -> dbLogType = "IMPORT";
                case 2 -> dbLogType = "EXPORT";
                case 3 -> dbLogType = "RETURN";
                case 4 -> dbLogType = "CANCEL";
                default -> {
                    return Map.of("ok", false, "message", "Invalid logType (1=IMPORT,2=EXPORT,3=RETURN,4=CANCEL).");
                }
            }

            BigDecimal unitCost = parseBigDecimalSafe(unitCostStr);
            if ("IMPORT".equals(dbLogType)) {
                if (unitCostStr == null || unitCostStr.trim().isEmpty()) return Map.of("ok", false, "message", "Please enter import unit cost (unitCost).");
                if (unitCost == null) return Map.of("ok", false, "message", "Invalid unit cost (numbers only).");
                if (unitCost.compareTo(BigDecimal.ZERO) < 0) return Map.of("ok", false, "message", "Unit cost must be >= 0.");
            } else {
                if (unitCost == null || unitCost.compareTo(BigDecimal.ZERO) < 0) unitCost = BigDecimal.ZERO;
            }

            // image
			if (variantImage != null && !variantImage.isEmpty()) {
				String imgErr = MyValidate.validateImageFile(variantImage, MAX_IMAGE_BYTES);
                if (imgErr != null) return Map.of("ok", false, "message", imgErr);
				savedVariantImage = saveFile(variantImage);
			}

			ProductVariant variant = new ProductVariant();
			variant.setProductId(productId);

            // Entity field đang là VarianName (thiếu t) => vẫn set theo entity
			variant.setVarianName(vName);
			variant.setSKU(vSku);
			variant.setImage(savedVariantImage);
			variant.setPrice(vPrice);
            variant.setStockQuantity(vQty);
			variant.setStatus(true);
			variant.setCreatedAt(LocalDateTime.now());
			variant.setUpdatedAt(LocalDateTime.now());

            try {
			productVariantRepository.createProductVariant(variant);
            } catch (Exception dbEx) {
                String msg = dbEx.getMessage() != null ? dbEx.getMessage().toLowerCase() : "";
                if (msg.contains("unique") || msg.contains("duplicate") || msg.contains("uq_") || msg.contains("sku")) {
                    if (savedVariantImage != null) safeDeleteUploadedFileIfAny(savedVariantImage);
                    return Map.of("ok", false, "message", "SKU already exists. Please choose another SKU.");
                }
                if (savedVariantImage != null) safeDeleteUploadedFileIfAny(savedVariantImage);
                return Map.of("ok", false, "message", "Failed to save variant: " + dbEx.getMessage());
            }

			if (variant.getVariantId() == null) {
                if (savedVariantImage != null) safeDeleteUploadedFileIfAny(savedVariantImage);
                return Map.of("ok", false, "message", "Create variant failed (VariantID missing after insert).");
            }

            // inventory log
            int prevRemaining;
            try {
                prevRemaining = inventoryService.getStock(variant.getVariantId().intValue());
			} catch (Exception ignore) {
                prevRemaining = 0;
			}

			int delta;
			switch (dbLogType) {
                case "EXPORT" -> delta = -vQty;
                case "RETURN" -> delta = vQty;
                case "CANCEL" -> delta = -vQty;
                case "IMPORT" -> delta = vQty;
                default -> delta = vQty;
            }
            int newRemaining = Math.max(0, prevRemaining + delta);

            if (vQty > 0 || "IMPORT".equals(dbLogType)) {
				InventoryLog log = new InventoryLog();
				log.setVariantId(variant.getVariantId());
				log.setLogType(dbLogType);
                log.setQuantity(vQty);
                log.setUnitCost(unitCost);
				log.setRemaining(newRemaining);
                log.setRefOrderId(refOrderId == null ? null : String.valueOf(refOrderId));
				log.setCreatedAt(LocalDateTime.now());

                inventoryService.addLog(log); // fail => rollback
			}

			res.put("ok", true);
			res.put("variantId", variant.getVariantId());
			res.put("image", savedVariantImage);
			return res;

		} catch (Exception e) {
            if (savedVariantImage != null) safeDeleteUploadedFileIfAny(savedVariantImage);
            return Map.of("ok", false, "message", "Create variant failed: " + e.getMessage());
		}
	}

	// =================== DETAIL ===================

	public ProductDetailResponse getProductDetail(Integer productId) {
		Product p = productRepository.findById(productId);
		if (p == null) {
			return new ProductDetailResponse(false, null, Collections.emptyList(), Collections.emptyList());
		}

		p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
		p.setShopName(safeShopName(p.getShopId()));

		List<ProductVariant> variants = productVariantRepository.findByProductId(productId);
        if (variants == null) variants = Collections.emptyList();

		List<OptionPair> optionPairs = parseProductOptionToPairs(p.getProductOption());

        // ✅ map về DTO có variantName chuẩn
        List<VariantDTO> variantDTOs = variants.stream()
                .map(VariantDTO::fromEntity)
                .collect(Collectors.toList());

		return new ProductDetailResponse(true, p, variantDTOs, optionPairs);
	}

	// =================== FILE HELPERS ===================

    public String saveFile(MultipartFile file) throws IOException {
		File dir = new File(UPLOAD_DIR);
        if (!dir.exists()) dir.mkdirs();

		String original = Objects.requireNonNullElse(file.getOriginalFilename(), "file");
		String fileName = UUID.randomUUID() + "_" + original.replaceAll("[\\s]+", "_");

		file.transferTo(new File(dir, fileName));
		return fileName;
	}

    public List<OptionPair> parseProductOptionToPairs(String productOptionJson) {
        if (productOptionJson == null || productOptionJson.isBlank()) return Collections.emptyList();
        try {
            Map<String, Object> map = MAPPER.readValue(productOptionJson, new TypeReference<Map<String, Object>>() {});
			List<OptionPair> list = new ArrayList<>();
			for (Map.Entry<String, Object> e : map.entrySet()) {
				String valueStr;
				Object v = e.getValue();

                if (v == null) valueStr = "";
                else if (v instanceof List<?> lv) {
					valueStr = lv.stream().map(String::valueOf).collect(Collectors.joining(", "));
                } else if (v instanceof Map<?, ?>) {
					valueStr = MAPPER.writeValueAsString(v);
				} else {
					valueStr = String.valueOf(v);
				}
				list.add(new OptionPair(e.getKey(), valueStr));
			}
			return list;
		} catch (Exception ex) {
			return Collections.emptyList();
		}
	}

    public String buildCategoryOptionFromProductOption(String productOptionJson) throws IOException {
        if (productOptionJson == null || productOptionJson.isBlank()) return null;

        Map<String, Object> productOptMap = MAPPER.readValue(productOptionJson, new TypeReference<Map<String, Object>>() {});
        if (productOptMap == null || productOptMap.isEmpty()) return null;

		Map<String, String> catOptMap = new LinkedHashMap<>();
		int i = 1;
		for (String key : productOptMap.keySet()) {
            if (key == null) continue;
			String k = key.trim();
            if (k.isEmpty()) continue;
			catOptMap.put("option " + i, k);
			i++;
		}

        if (catOptMap.isEmpty()) return null;
		return MAPPER.writeValueAsString(catOptMap);
	}

	// =================== DTOs ===================

	public static class ProductCreateRequest {
		public Integer categoryId;
        public Integer shopId; // null = platform
		public String productName;
		public String description;
		public String productOption; // JSON/Text
        public String variantConfig;
		public Integer status; // 0/1

        public Boolean variantEnabled;
        public List<VariantCreateRequest> variants;

        public Integer getCategoryId() { return categoryId; }
        public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }

        public Integer getShopId() { return shopId; }
        public void setShopId(Integer shopId) { this.shopId = shopId; }

        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public String getProductOption() { return productOption; }
        public void setProductOption(String productOption) { this.productOption = productOption; }

        public String getVariantConfig() { return variantConfig; }
        public void setVariantConfig(String variantConfig) { this.variantConfig = variantConfig; }

        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }

        public Boolean getVariantEnabled() { return variantEnabled; }
        public void setVariantEnabled(Boolean variantEnabled) { this.variantEnabled = variantEnabled; }

        public List<VariantCreateRequest> getVariants() { return variants; }
        public void setVariants(List<VariantCreateRequest> variants) { this.variants = variants; }
    }

    public static class VariantCreateRequest {
        public String variantName;
		public String sku;
		public Double price;
        public Integer quantity;
        public String image;

        public String getVariantName() { return variantName; }
        public void setVariantName(String variantName) { this.variantName = variantName; }

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }

        public Double getPrice() { return price; }
        public void setPrice(Double price) { this.price = price; }

        public Integer getQuantity() { return quantity; }
        public void setQuantity(Integer quantity) { this.quantity = quantity; }

        public String getImage() { return image; }
        public void setImage(String image) { this.image = image; }
    }

    public static class OptionPair {
        public String key;
        public String value;

        public OptionPair() {}

        public OptionPair(String key, String value) {
            this.key = key;
            this.value = value;
        }

        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }

        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
    }

    /**
     * ✅ DTO chuẩn để Thymeleaf đọc được ${v.variantName}
     * Entity vẫn đang là varianName => map sang variantName.
     */
    public static class VariantDTO {
        public Long variantId;
        public Integer productId;
        public String variantName;          // ✅ chuẩn
        public String sku;
        public String image;
        public Double price;
        public Integer stockQuantity;
        public Boolean status;
        public LocalDateTime createdAt;
        public LocalDateTime updatedAt;

        // Optional (nếu view có dùng sold thì add vào)
        public Integer sold = 0;

        public static VariantDTO fromEntity(ProductVariant v) {
            VariantDTO d = new VariantDTO();
            d.variantId = v.getVariantId();
            d.productId = v.getProductId();

            // ✅ map từ entity (getVarianName) -> DTO (variantName)
            d.variantName = v.getVarianName();

            d.sku = v.getSKU();
            d.image = v.getImage();
            d.price = v.getPrice();
            d.stockQuantity = v.getStockQuantity();
            d.status = v.getStatus();
            d.createdAt = v.getCreatedAt();
            d.updatedAt = v.getUpdatedAt();

            // Nếu entity có getSold() thì map, không có thì giữ 0
            try {
                var m = v.getClass().getMethod("getSold");
                Object val = m.invoke(v);
                if (val instanceof Number n) d.sold = n.intValue();
            } catch (Exception ignore) {}

            return d;
        }

        public Long getVariantId() { return variantId; }
        public void setVariantId(Long variantId) { this.variantId = variantId; }

        public Integer getProductId() { return productId; }
        public void setProductId(Integer productId) { this.productId = productId; }

        public String getVariantName() { return variantName; }
        public void setVariantName(String variantName) { this.variantName = variantName; }

        public String getSku() { return sku; }
        public void setSku(String sku) { this.sku = sku; }

        public String getImage() { return image; }
        public void setImage(String image) { this.image = image; }

        public Double getPrice() { return price; }
        public void setPrice(Double price) { this.price = price; }

        public Integer getStockQuantity() { return stockQuantity; }
        public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }

        public Boolean getStatus() { return status; }
        public void setStatus(Boolean status) { this.status = status; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

        public Integer getSold() { return sold; }
        public void setSold(Integer sold) { this.sold = sold; }
	}

	public static class ProductDetailResponse {
		public boolean ok;
		public Product product;
		public List<VariantDTO> variants;
		public List<OptionPair> productOptionPairs;

        public ProductDetailResponse() {}

        public ProductDetailResponse(boolean ok, Product product, List<VariantDTO> variants, List<OptionPair> productOptionPairs) {
			this.ok = ok;
			this.product = product;
			this.variants = variants;
			this.productOptionPairs = productOptionPairs;
		}

        public boolean isOk() { return ok; }
        public void setOk(boolean ok) { this.ok = ok; }

        public Product getProduct() { return product; }
        public void setProduct(Product product) { this.product = product; }

        public List<VariantDTO> getVariants() { return variants; }
        public void setVariants(List<VariantDTO> variants) { this.variants = variants; }

        public List<OptionPair> getProductOptionPairs() { return productOptionPairs; }
        public void setProductOptionPairs(List<OptionPair> productOptionPairs) { this.productOptionPairs = productOptionPairs; }
    }

    // =================== CREATE PRODUCT + VARIANTS (JSON) ===================

    @Transactional
    public Map<String, Object> createProductWithVariantsJson(ProductCreateRequest req) {
        req.setProductName(trimOrNull(req.getProductName()));
        req.setDescription(trimOrNull(req.getDescription()));
        Integer safeShopId = (req.getShopId() != null && req.getShopId() > 0) ? req.getShopId() : null;

        if (!Boolean.TRUE.equals(req.getVariantEnabled())) {
            return Map.of("ok", false, "message", "Do not call this method when variantEnabled=false.");
        }
        if (req.getVariants() == null || req.getVariants().isEmpty()) {
            return Map.of("ok", false, "message", "Variants are enabled. Please create at least 1 variant before saving the product.");
        }

        MyValidate.SimpleErrors errs = new MyValidate.SimpleErrors();
        MyValidate.validateProductBasic(req.getProductName(), req.getCategoryId(), safeShopId, req.getStatus(), errs);
        if (errs.hasErrors()) {
            return Map.of("ok", false, "message", errs.firstMessage(), "errors", errs.all());
        }

        boolean dupName = productRepository.existsNameInShopExceptId(safeShopId, req.getProductName(), null);
        if (dupName) {
            return Map.of("ok", false, "message", "Product name already exists in " + safeShopName(safeShopId) + ".");
        }

        // validate variants + duplicate sku in request
        Set<String> seenSku = new HashSet<>();
        for (int i = 0; i < req.getVariants().size(); i++) {
            VariantCreateRequest v = req.getVariants().get(i);

            String vName = trimOrNull(v.getVariantName());
            String vSku = MyValidate.normalizeSku(v.getSku());

            if (vName == null) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": missing variant name.");
            if (MyValidate.isBlank(vSku)) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": missing SKU.");

            if (!seenSku.add(vSku.toUpperCase())) {
                return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": duplicate SKU in the request (" + vSku + ").");
            }

            if (v.getPrice() == null) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": missing price.");
            if (v.getPrice() < 0) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": price must be >= 0.");

            if (v.getQuantity() == null) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": missing quantity.");
            if (v.getQuantity() < 0) return Map.of("ok", false, "message", "Variant #" + (i + 1) + ": quantity must be >= 0.");
        }

        try {
            Product p = new Product();
            p.setCategoryId(req.getCategoryId());
            p.setShopId(safeShopId);
            p.setProductName(req.getProductName());
            p.setDescription(req.getDescription());
            p.setProductOption(req.getProductOption());
            p.setStatus(req.getStatus() == null ? 1 : req.getStatus());
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());

            Integer productId = productRepository.createProductReturningId(p);
            if (productId == null) {
                return Map.of("ok", false, "message", "Could not retrieve ProductID after product creation.");
            }

            List<Long> createdVariantIds = new ArrayList<>();

            for (int i = 0; i < req.getVariants().size(); i++) {
                VariantCreateRequest vReq = req.getVariants().get(i);
                String vName = trimOrNull(vReq.getVariantName());
                String vSku = MyValidate.normalizeSku(vReq.getSku());

                boolean dupSkuDb = productVariantRepository.existsSKUInProduct(productId.longValue(), vSku, null);
                if (dupSkuDb) {
                    throw new RuntimeException("SKU already exists in this product: " + vSku);
                }

                ProductVariant v = new ProductVariant();
                v.setProductId(productId);
                v.setVarianName(vName); // entity name
                v.setSKU(vSku);
                v.setImage(null);
                v.setPrice(vReq.getPrice());
                v.setStockQuantity(vReq.getQuantity());
                v.setStatus(true);
                v.setCreatedAt(LocalDateTime.now());
                v.setUpdatedAt(LocalDateTime.now());

                try {
                    productVariantRepository.createProductVariant(v);
                } catch (Exception dbEx) {
                    String msg = (dbEx.getMessage() == null) ? "" : dbEx.getMessage().toLowerCase();
                    if (msg.contains("unique") || msg.contains("duplicate") || msg.contains("uq_") || msg.contains("sku")) {
                        throw new RuntimeException("Variant #" + (i + 1) + ": SKU already exists - " + vSku);
                    }
                    throw dbEx;
                }

                if (v.getVariantId() == null) {
                    throw new RuntimeException("Create variant failed (VariantID is missing).");
                }

                createdVariantIds.add(v.getVariantId());
            }

            return Map.of("ok", true, "productId", productId, "variantIds", createdVariantIds);

        } catch (RuntimeException ex) {
            return Map.of("ok", false, "message", ex.getMessage());
        } catch (Exception e) {
            return Map.of("ok", false, "message", "Create product + variants failed: " + e.getMessage());
        }
	}

	// =================== UPDATE OPTION / VARIANT CONFIG ===================

	public Map<String, Object> updateProductOption(Integer productId, String productOption) {
		Map<String, Object> res = new HashMap<>();
		try {
			Product p = productRepository.findById(productId);
            if (p == null) return Map.of("ok", false, "message", "Product not found.");

			String toSave = null;
			if (productOption != null) {
				String raw = productOption.trim();
				if (!raw.isEmpty()) {
					boolean looksLikeJson = raw.startsWith("{") || raw.startsWith("[");
					if (looksLikeJson) {
						try {
							toSave = MAPPER.writeValueAsString(MAPPER.readTree(raw));
						} catch (Exception parseErr) {
							toSave = raw;
						}
					} else {
						toSave = raw;
					}
				}
			}

			int rows = productRepository.updateProductOption(productId, toSave);
            if (rows <= 0) return Map.of("ok", false, "message", "Failed to update productOption.");

			// Sync CategoryOption
			try {
				Integer categoryId = p.getCategoryId();
				if (categoryId != null) {
					Category cat = categoryRepository.findById(categoryId);
					if (cat != null) {
						String catOptJson = null;
						if (toSave != null && toSave.trim().startsWith("{")) {
							catOptJson = buildCategoryOptionFromProductOption(toSave);
						} else if (toSave == null || toSave.isBlank()) {
							catOptJson = null;
						}

						if (catOptJson != null || toSave == null || toSave.isBlank()) {
							cat.setCategoryOption(catOptJson);
							cat.setUpdatedAt(LocalDateTime.now());
							categoryRepository.updateCategory(cat);
							res.put("categoryOption", catOptJson);
						}
					}
				}
			} catch (Exception syncEx) {
				System.err.println("Sync CategoryOption error: " + syncEx.getMessage());
			}

			res.put("ok", true);
			res.put("productId", productId);
			res.put("productOption", toSave);
			return res;

		} catch (Exception e) {
            return Map.of("ok", false, "message", "Update productOption failed: " + e.getMessage());
		}
	}

	public Map<String, Object> updateVariantConfig(Integer productId, Map<String, Object> cfg) {
		Map<String, Object> res = new HashMap<>();
		try {
			Product p = productRepository.findById(productId);
            if (p == null) return Map.of("ok", false, "message", "Product not found.");

			String json = null;
			if (cfg != null) {
				Map<String, Object> cleaned = new LinkedHashMap<>();
				for (Map.Entry<String, Object> e : cfg.entrySet()) {
					Object v = e.getValue();
                    if (v == null) continue;
                    if (v instanceof String s && s.trim().isEmpty()) continue;
					cleaned.put(e.getKey(), v);
				}
				json = cleaned.isEmpty() ? null : MAPPER.writeValueAsString(cleaned);
			}

			int rows = productRepository.updateVariantConfig(productId, json);
            if (rows <= 0) return Map.of("ok", false, "message", "Failed to update variantConfig.");

			res.put("ok", true);
			res.put("productId", productId);
			res.put("variantConfig", json);
			return res;

		} catch (Exception e) {
            return Map.of("ok", false, "message", "Update variantConfig failed: " + e.getMessage());
		}
	}

	// =================== READ (single) ===================

	public Product findById(Integer productId) {
        if (productId == null || productId <= 0) return null;
		try {
			return productRepository.findById(productId);
		} catch (Exception e) {
			return null;
		}
	}

	public Product findByIdWithNames(Integer productId) {
		Product p = findById(productId);
		if (p != null) {
			p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
			p.setShopName(safeShopName(p.getShopId()));
		}
		return p;
	}

	// =================== PRICE HELPERS ===================

	public Map<Integer, Double> buildMinPriceMap(List<Product> products) {
        if (products == null || products.isEmpty()) return Map.of();
		Map<Integer, Double> map = new HashMap<>();
		for (Product p : products) {
			Double minPrice = productVariantRepository.getMinPriceOfProduct(p.getProductId());
			map.put(p.getProductId(), minPrice);
		}
		return map;
	}

	public Map<Integer, Double> buildMaxPriceMap(List<Product> products) {
        if (products == null || products.isEmpty()) return Map.of();
		Map<Integer, Double> map = new HashMap<>();
		for (Product p : products) {
			Double maxPrice = productVariantRepository.getMaxPriceOfProduct(p.getProductId());
			map.put(p.getProductId(), maxPrice);
		}
		return map;
	}

	public boolean belongsToShop(Integer productId, Integer shopId) {
		Product p = findById(productId);
        if (p == null) return false;
		return Objects.equals(shopId, p.getShopId());
	}

	public List<Product> findProductsByShopId(Integer shopId) {
		List<Product> products = productRepository.findByShopId(shopId);
		for (Product p : products) {
			p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
			p.setShopName(safeShopName(p.getShopId()));
		}
		return products;
	}

    // =================== SEARCH / COUNT ADMIN ===================

	public List<Product> searchProductsForAdmin(Integer shopId, String keyword, Integer categoryId, String status,
			Double minPrice, Double maxPrice, Integer month, int page, int size) {

		int offset = Math.max(0, (page - 1) * size);

		List<Product> products = productRepository.findAdminFiltered(shopId, trimOrNull(keyword), categoryId,
				trimOrNull(status), minPrice, maxPrice, month, offset, size);

		for (Product p : products) {
			p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
			p.setShopName(safeShopName(p.getShopId()));
		}
        return products;
    }

    public int countProductsForAdmin(Integer shopId, String keyword, Integer categoryId, String status,
                                     Double minPrice, Double maxPrice, Integer month) {
		return productRepository.countAdminFiltered(shopId, trimOrNull(keyword), categoryId, trimOrNull(status),
				minPrice, maxPrice, month);
	}

	public List<Product> searchProductsForAdmin(Integer shopId, String keyword, Integer categoryId, String status,
			Double minPrice, Double maxPrice, int page, int size) {
		int offset = Math.max(0, (page - 1) * size);

		List<Product> products = productRepository.findAdminFiltered(shopId, trimOrNull(keyword), categoryId,
				trimOrNull(status), minPrice, maxPrice, offset, size);

		for (Product p : products) {
			p.setCategoryName(categoryRepository.getCategoryNameById(p.getCategoryId()));
			p.setShopName(safeShopName(p.getShopId()));
		}
        return products;
    }

    public int countProductsForAdmin(Integer shopId, String keyword, Integer categoryId, String status,
                                     Double minPrice, Double maxPrice) {
		return productRepository.countAdminFiltered(shopId, trimOrNull(keyword), categoryId, trimOrNull(status),
				minPrice, maxPrice);
	}

	public List<Product> searchProducts(Integer shopId, String keyword, int limit) {
		return productRepository.searchProductsWithLimit(shopId, keyword, limit);
	}

    // =================== UPDATE VARIANT INLINE ===================

	@Transactional
	public Map<String, Object> updateVariantInline(Integer productId, Integer variantId, String variantName, String sku,
			Double price, Integer quantity, Boolean status) {
		try {
			if (productId == null || productId <= 0 || variantId == null || variantId <= 0) {
                return Map.of("ok", false, "message", "Missing productId/variantId.");
			}

			ProductVariant v = productVariantRepository.findById(Long.valueOf(variantId));
            if (v == null) return Map.of("ok", false, "message", "Variant not found.");

			if (v.getProductId() == null || !Objects.equals(v.getProductId(), productId)) {
                return Map.of("ok", false, "message", "Variant does not belong to this product.");
			}

			String vName = trimOrNull(variantName);
			String vSku = MyValidate.normalizeSku(sku);
			Double vPrice = (price == null) ? null : price;
            Integer newQty = (quantity == null) ? null : quantity;

            if (vName == null) return Map.of("ok", false, "message", "Variant name cannot be empty.");
            if (MyValidate.isBlank(vSku)) return Map.of("ok", false, "message", "SKU cannot be empty.");
            if (vPrice != null && vPrice < 0) return Map.of("ok", false, "message", "Price must be >= 0.");
            if (newQty != null && newQty < 0) return Map.of("ok", false, "message", "Stock must be >= 0.");

            boolean dup = productVariantRepository.existsSKUInProduct(Long.valueOf(productId), vSku, Long.valueOf(variantId));
            if (dup) return Map.of("ok", false, "message", "SKU already exists in this product.");

            int oldQty = (v.getStockQuantity() == null) ? 0 : v.getStockQuantity();
            int finalQty = (newQty == null) ? oldQty : newQty;

            int rows = productVariantRepository.updateVariantBasic(
                    Long.valueOf(variantId),
                    vName,
                    vSku,
                    vPrice,
                    finalQty,
                    (status == null ? Boolean.TRUE : status),
                    LocalDateTime.now()
			);

            if (rows <= 0) return Map.of("ok", false, "message", "Update variant failed.");

            if (newQty != null && newQty != oldQty) {
                int delta = newQty - oldQty;

                InventoryLog log = new InventoryLog();
                log.setVariantId(Long.valueOf(variantId));
                log.setLogType("IMPORT");
                log.setQuantity(delta);
                log.setRemaining(newQty);
                log.setUnitCost(BigDecimal.ZERO);
                log.setRefOrderId(null);
                log.setCreatedAt(LocalDateTime.now());

                inventoryService.addLog(log);
			}

			return Map.of("ok", true, "variantId", variantId);

		} catch (Exception e) {
            return Map.of("ok", false, "message", "Update variant failed: " + e.getMessage());
		}
	}

    // =================== DELETE VARIANT INLINE (SOFT) ===================

	@Transactional
	public Map<String, Object> deleteVariantInline(Integer productId, Integer variantId) {
		try {
			if (productId == null || productId <= 0 || variantId == null || variantId <= 0) {
                return Map.of("ok", false, "message", "Missing productId/variantId.");
			}

			ProductVariant v = productVariantRepository.findById(Long.valueOf(variantId));
            if (v == null) return Map.of("ok", false, "message", "Variant not found.");

			if (v.getProductId() == null || !Objects.equals(v.getProductId(), productId)) {
                return Map.of("ok", false, "message", "Variant does not belong to this product.");
			}

			int rows = productVariantRepository.softDisableById(Long.valueOf(variantId), LocalDateTime.now());
            if (rows <= 0) return Map.of("ok", false, "message", "Soft delete variant failed.");

			return Map.of("ok", true);

		} catch (Exception e) {
            return Map.of("ok", false, "message", "Delete variant failed: " + e.getMessage());
		}
	}

    // =================== SYNC PRODUCT_OPTION WHEN CATEGORY_OPTION CHANGES ===================

    public void syncProductOptionsForCategory(Integer categoryId, String oldCategoryOptionJson, String newCategoryOptionJson) {
        if (categoryId == null) return;
        if (Objects.equals(oldCategoryOptionJson, newCategoryOptionJson)) return;

		Map<String, Object> oldMap = parseJsonToMap(oldCategoryOptionJson);
		Map<String, Object> newMap = parseJsonToMap(newCategoryOptionJson);

		boolean oldEmpty = (oldMap == null || oldMap.isEmpty());
		boolean newEmpty = (newMap == null || newMap.isEmpty());

        if (oldEmpty && newEmpty) return;

		List<Product> products = productRepository.findByCategoryId(categoryId);
        if (products == null || products.isEmpty()) return;

		if (!oldEmpty && newEmpty) {
			for (Product p : products) {
				if (p.getProductOption() != null && !p.getProductOption().isBlank()) {
					try {
						productRepository.updateProductOption(p.getProductId(), null);
					} catch (Exception e) {
                        System.err.println("Clear productOption failed (productId=" + p.getProductId() + "): " + e.getMessage());
					}
				}
			}
			return;
		}

		Set<String> oldKeys = (oldMap != null) ? oldMap.keySet() : Collections.emptySet();
		Set<String> newKeys = (newMap != null) ? newMap.keySet() : Collections.emptySet();

		Set<String> removedKeys = new HashSet<>(oldKeys);
		removedKeys.removeAll(newKeys);

		Set<String> addedKeys = new HashSet<>(newKeys);
		addedKeys.removeAll(oldKeys);

        if (removedKeys.isEmpty() && addedKeys.isEmpty()) return;

		for (Product p : products) {
			Map<String, Object> poMap = parseJsonToMap(p.getProductOption());

			if (poMap == null) {
                if (addedKeys.isEmpty()) continue;
				poMap = new LinkedHashMap<>();
			}

			boolean changed = false;

			for (String key : removedKeys) {
                if (poMap.remove(key) != null) changed = true;
			}

			for (String key : addedKeys) {
				if (!poMap.containsKey(key)) {
					poMap.put(key, "");
					changed = true;
				}
			}

			if (changed) {
				try {
					String newJson = poMap.isEmpty() ? null : MAPPER.writeValueAsString(poMap);
					productRepository.updateProductOption(p.getProductId(), newJson);
				} catch (Exception e) {
                    System.err.println("Sync productOption failed (productId=" + p.getProductId() + "): " + e.getMessage());
                }
				}
			}
		}

    public Map<String, Object> parseJsonToMap(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }

	// =================== UPDATE BASIC (NAME + MAIN IMAGE) ===================

	@Transactional
	public Map<String, Object> updateBasic(Integer productId, String productName, MultipartFile mainImageFile) {
        try {
            if (productId == null || productId <= 0) return Map.of("ok", false, "message", "Missing productId.");

			String newName = trimOrNull(productName);
            if (newName == null) return Map.of("ok", false, "message", "Product name cannot be empty.");

            Product p = productRepository.findById(productId);
            if (p == null) return Map.of("ok", false, "message", "Product not found.");

			Integer shopId = (p.getShopId() != null && p.getShopId() > 0) ? p.getShopId() : null;

			String oldName = trimOrNull(p.getProductName());
			boolean isSameName = (oldName != null && oldName.equalsIgnoreCase(newName));

			if (!isSameName) {
				boolean dup = productRepository.existsNameInShopExceptId(shopId, newName, productId);
				if (dup) {
                    return Map.of("ok", false, "message", "Product name already exists in " + safeShopName(shopId) + ".");
                }
				}

			String newImageName = null;
			String oldImageName = trimOrNull(p.getImage());

			if (mainImageFile != null && !mainImageFile.isEmpty()) {
				String imgErr = MyValidate.validateImageFile(mainImageFile, MAX_IMAGE_BYTES);
                if (imgErr != null) return Map.of("ok", false, "message", imgErr);
				newImageName = saveFile(mainImageFile);
			}

            int rows = productRepository.updateBasic(
                    productId,
                    newName,
                    (newImageName != null ? newImageName : oldImageName),
                    LocalDateTime.now()
            );

            if (rows <= 0) {
                if (newImageName != null) safeDeleteUploadedFile(newImageName);
                return Map.of("ok", false, "message", "Update product failed.");
            }

			if (newImageName != null && oldImageName != null && !oldImageName.isBlank()
					&& !oldImageName.equalsIgnoreCase(newImageName)) {
				safeDeleteUploadedFile(oldImageName);
			}

            return Map.of(
                    "ok", true,
                    "productId", productId,
                    "productName", newName,
                    "image", (newImageName != null ? newImageName : oldImageName)
            );

        } catch (Exception e) {
            return Map.of("ok", false, "message", "Update failed: " + e.getMessage());
	}
    }

    public void safeDeleteUploadedFile(String fileName) {
		try {
            if (fileName == null || fileName.isBlank()) return;
            if ("no-image.png".equalsIgnoreCase(fileName)) return;

			File f = new File(UPLOAD_DIR, fileName);
            if (f.exists() && f.isFile()) f.delete();
        } catch (Exception ignored) {}
    }

    public void safeDeleteUploadedFileIfAny(String fileName) {
        try {
            String fn = trimOrNull(fileName);
            if (fn == null) return;
            if ("no-image.png".equalsIgnoreCase(fn)) return;

            File f = new File(UPLOAD_DIR, fn);
            if (f.exists() && f.isFile()) f.delete();
        } catch (Exception ignored) {}
    }

    // =================== SOFT DELETE PRODUCT ===================

	@Transactional
	public Map<String, Object> deleteProduct(Integer productId) {
		try {
            if (productId == null || productId <= 0) return Map.of("ok", false, "message", "Missing productId.");

            Product p = productRepository.findById(productId);
            if (p == null) return Map.of("ok", false, "message", "Product not found.");

			try {
				productVariantRepository.softDisableByProductId(productId, LocalDateTime.now());
            } catch (Exception ignored) {}

			String oldImage = trimOrNull(p.getImage());
			if (oldImage != null) {
				safeDeleteUploadedFile(oldImage);
                try { productRepository.updateProductImage(productId, null); } catch (Exception ignored) {}
            }

			int rows = productRepository.softDeleteById(productId, LocalDateTime.now());
            if (rows <= 0) return Map.of("ok", false, "message", "Soft delete product failed.");

            return Map.of("ok", true, "message", "Product soft-deleted successfully.", "productId", productId);

        } catch (Exception e) {
            return Map.of("ok", false, "message", "Delete product failed: " + e.getMessage());
        }
    }

    public List<ProductVariant> safeFindVariants(Integer productId) {
		try {
			List<ProductVariant> list = productVariantRepository.findByProductId(productId);
			return (list != null) ? list : Collections.emptyList();
		} catch (Exception e) {
			return Collections.emptyList();
		}
	}

    // =================== HARD DELETE PRODUCT ===================

	@Transactional
	public Map<String, Object> hardDeleteProduct(Integer productId) {
		try {
            if (productId == null || productId <= 0) return Map.of("ok", false, "message", "Missing productId.");

            Product p = productRepository.findById(productId);
            if (p == null) return Map.of("ok", false, "message", "Product not found.");

			List<ProductVariant> variants = safeFindVariants(productId);

			try {
				String cover = trimOrNull(p.getImage());
                if (cover != null) safeDeleteUploadedFileIfAny(cover);
            } catch (Exception ignored) {}

			try {
				for (ProductVariant v : variants) {
                    if (v == null) continue;
					String img = (v.getImage() != null) ? v.getImage().trim() : null;
                    if (img != null && !img.isBlank()) safeDeleteUploadedFileIfAny(img);
                }
            } catch (Exception ignored) {}

            try {
				productVariantRepository.deleteByProductId(productId);
			} catch (Exception e) {
                return Map.of("ok", false, "message", "Cannot delete variants: " + e.getMessage());
            }

            try {
				int rows = productRepository.hardDeleteById(productId);
                if (rows <= 0) return Map.of("ok", false, "message", "Permanent delete product failed.");
            } catch (Exception e) {
                return Map.of("ok", false, "message", "Cannot delete product: " + e.getMessage());
            }

            return Map.of("ok", true, "message", "Product permanently deleted.", "productId", productId);

        } catch (Exception e) {
            return Map.of("ok", false, "message", "Permanent delete failed: " + e.getMessage());
        }
    }

    // =================== CHECK INACTIVE ===================

	public boolean isInactive(Integer productId) {
        if (productId == null || productId <= 0) return false;
        try { return productRepository.isInactive(productId); }
        catch (Exception e) { return false; }
    }

    public boolean canHardDeleteProduct(Integer productId) {
        if (productId == null || productId <= 0) return false;
        if (!isInactive(productId)) return false;

        try {
            List<ProductVariant> vars = productVariantRepository.findByProductId(productId);
            return vars == null || vars.isEmpty();
        } catch (Exception e) {
			return false;
        }
    }

    // =================== TOP / STATS ===================

    public List<TopProductDTO> getTopSellingProducts(int limit) {
        return productRepository.findTopSellingProducts(limit);
    }
    
    // Top sản phẩm bán chạy theo khoảng thời gian
    public List<TopProductDTO> getTopSellingProductsByDateRange(int limit, LocalDateTime startDate, LocalDateTime endDate) {
        return productRepository.findTopSellingProductsByDateRange(limit, startDate, endDate);
    }
    
    // Top sản phẩm bán chạy tuần này
    public List<TopProductDTO> getTopSellingProductsThisWeek(int limit) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekStart = now.minusWeeks(1);
        return productRepository.findTopSellingProductsByDateRange(limit, weekStart, now);
    }
    
    // Top sản phẩm bán chạy tháng này
    public List<TopProductDTO> getTopSellingProductsThisMonth(int limit) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime monthStart = now.minusMonths(1);
        return productRepository.findTopSellingProductsByDateRange(limit, monthStart, now);
    }
    
    // Top sản phẩm bán chạy theo shop
    public List<TopProductDTO> getTopSellingProductsByShop(int shopId, int limit) {
        return productRepository.findTopSellingProductsByShop(shopId, limit);
    }
    
    // Sản phẩm bán chậm (để xem xét giảm giá hoặc ngừng kinh doanh)
    public List<TopProductDTO> getSlowMovingProducts(int limit) {
        return productRepository.findSlowMovingProducts(limit);
    }
    
    // Thống kê tồn kho
    public List<Object[]> getInventoryStats() {
        return productRepository.getInventoryStatsByLogType();
    }
    
    public Long countActiveProducts() {
        return productRepository.countActiveProducts();
    }
    
    public Map<String, Object> getProductForMb(int pageSize, int pageIndex) {
        return productRepository.getProductForMb(pageSize, pageIndex);
    }
    
    /**
     * Đếm tổng số sản phẩm của shop
     */
    public int countProductsByShop(Integer shopId) {
        return productRepository.countByShopId(shopId);
    }
    
    /**
     * Đếm số sản phẩm đang hoạt động
     */
    public int countActiveProductsByShop(Integer shopId) {
        return productRepository.countByShopIdAndStatus(shopId, 1); // Status = 1: Active
    }
    
    /**
     * Đếm sản phẩm sắp hết hàng
     */
//    public int countLowStockProducts(Integer shopId, int threshold) {
//        return variantRepository.countLowStockByShop(shopId, threshold);
//    }
    
    /**
     * Lấy danh sách sản phẩm bán chạy
     */
//    public List<ProductSalesDTO> getTopSellingProducts(Integer shopId, int limit) {
//
//        List<Map<String, Object>> results =
//                orderItemRepository.findTopSellingProducts(shopId, limit);
//
//        return results.stream()
//            .map(row -> {
//
//                Integer productId = ((Number) row.get("productId")).intValue();
//                String productName = (String) row.get("productName");
//                String imageUrl = (String) row.get("imageUrl");
//                Integer quantitySold = ((Number) row.get("quantitySold")).intValue();
//                BigDecimal revenue = (BigDecimal) row.get("revenue");
//
//                return new ProductSalesDTO(
//                        productId,
//                        productName,
//                        imageUrl,
//                        quantitySold,
//                        revenue
//                );
//            })
//            .collect(Collectors.toList());
//    }
//    
    /**
     * Lấy danh sách tất cả sản phẩm của shop
     */
    public List<Product> getProductsByShop(Integer shopId) {
        return productRepository.findByShopId(shopId);
    }

    public BigDecimal parseBigDecimalSafe(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        try {
            t = t.replace(",", "");
            return new BigDecimal(t);
        } catch (Exception e) {
            return null;
        }
    }
}
