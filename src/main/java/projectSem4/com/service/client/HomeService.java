package projectSem4.com.service.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import projectSem4.com.controller.webController.admin.ProductController;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.entities.ProductVariant;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.model.repositories.ProductVariantRepository;

@Service
public class HomeService {

	private final ProductController productController;

	@Autowired
	private ProductRepository productRepository;
	@Autowired
	private ProductVariantRepository productVariantRepository;

	HomeService(ProductController productController) {
		this.productController = productController;
	}

	public List<Product> findProductsByIdsKeepOrder(List<Integer> ids) {
		if (ids == null || ids.isEmpty())
			return List.of();

		// giữ nguyên thứ tự ids, nhưng bỏ null
		List<Integer> cleaned = ids.stream().filter(Objects::nonNull).collect(Collectors.toList());

		if (cleaned.isEmpty())
			return List.of();

		// ✅ Repo phải có method findByIds(List<Integer>) để lấy 1 lần theo IN (...)
		List<Product> fetched = productRepository.findByIds(cleaned);
		if (fetched == null || fetched.isEmpty())
			return List.of();

		// map theo productId để rebuild list theo đúng thứ tự "cleaned"
		Map<Integer, Product> byId = new HashMap<>();
		for (Product p : fetched) {
			if (p != null && p.getProductId() != null && !byId.containsKey(p.getProductId())) {
				byId.put(p.getProductId(), p);
			}
		}

		List<Product> ordered = new ArrayList<>();
		for (Integer pid : cleaned) {
			Product p = byId.get(pid);
			if (p == null)
				continue;

			// giống getLatest(): chỉ lấy status = 1
			if (p.getStatus() != null && p.getStatus() == 1) {
				ordered.add(p);
			}
		}

		return ordered;
	}

	public List<Product> getLatest(int limit) {
		List<Product> all = productRepository.findAll();

		// Trộn ngẫu nhiên danh sách sản phẩm
		Collections.shuffle(all);

		// Lọc các sản phẩm có status = 1 và giới hạn số lượng theo 'limit'
		return all.stream().filter(p -> p.getStatus() != null && p.getStatus() == 1).limit(limit)
				.collect(Collectors.toList());
	}

	public List<Product> getBestSellers(int limit) {
		// Nếu có sold_count thì lấy top
		// return productRepository.findTopBestSellers(limit);
		return getLatest(limit); // fallback
	}

	public List<Product> getOnSale(int limit) {
		// Nếu có cờ on_sale thì gọi repo
		return getLatest(limit); // fallback
	}

	public Map<Integer, Double> buildMinPriceMap(List<Product>... lists) {
		Map<Integer, Double> map = new HashMap<>();
		Set<Integer> productIds = Arrays.stream(lists).filter(Objects::nonNull).flatMap(List::stream)
				.map(Product::getProductId).filter(Objects::nonNull).collect(Collectors.toSet());

		for (Integer pid : productIds) {
			List<ProductVariant> variants = productVariantRepository.findByProductId(pid);
			Optional<Double> minVarPrice = variants == null ? Optional.empty()
					: variants.stream().map(ProductVariant::getPrice).filter(Objects::nonNull).min(Double::compareTo);

			map.put(pid, minVarPrice.orElse(null));
		}
		return map;
	}

	public Map<Integer, Double> buildMinPriceMapByIds(Set<Integer> productIds) {
		Map<Integer, Double> map = new HashMap<>();
		if (productIds == null || productIds.isEmpty())
			return map;

		for (Integer pid : productIds) {
			if (pid == null)
				continue;

			List<ProductVariant> variants = productVariantRepository.findByProductId(pid);
			Optional<Double> minVarPrice = (variants == null) ? Optional.empty()
					: variants.stream().map(ProductVariant::getPrice).filter(Objects::nonNull).min(Double::compareTo);

			map.put(pid, minVarPrice.orElse(null)); // giống y HomeController
		}
		return map;
	}

}