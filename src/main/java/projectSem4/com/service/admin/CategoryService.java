package projectSem4.com.service.admin;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import projectSem4.com.model.entities.Category;
import projectSem4.com.model.repositories.CategoryRepository;
import projectSem4.com.model.utils.CategoryValidator;

@Service
public class CategoryService {

	private static final String UPLOAD_DIR = "D:/uploads/category/";
	private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024; // 10MB

	@Autowired
	private CategoryRepository categoryRepo;

	@Autowired
	private CategoryValidator categoryValidator;

	@Autowired
	private ProductService productService;

	/* ========== Helpers ========== */
	private String validateFile(MultipartFile file) {
		if (file == null || file.isEmpty())
			return "Empty file.";
		if (file.getSize() > MAX_IMAGE_BYTES)
			return "Image is too large (maximum 10MB).";
		return null;
	}

	private String saveFile(MultipartFile file) throws IOException {
		File dir = new File(UPLOAD_DIR);
		if (!dir.exists() && !dir.mkdirs()) {
			throw new IOException("Unable to create directory: " + dir.getAbsolutePath());
		}
		String original = Objects.requireNonNullElse(file.getOriginalFilename(), "file");
		String fileName = UUID.randomUUID() + "_" + original.replaceAll("[\\s]+", "_");
		file.transferTo(new File(dir, fileName));
		return fileName; // store file name only
	}

	/* ========== CRUD ========== */
	public List<Category> getAll() {
		return categoryRepo.findAll();
	}

	public Category getById(int id) {
		return categoryRepo.findById(id);
	}

	public void create(Category category, MultipartFile imageFile) {
		try {
			if (imageFile != null && !imageFile.isEmpty()) {
				String err = validateFile(imageFile);
				if (err != null)
					throw new IllegalArgumentException(err);
				String savedName = saveFile(imageFile);
				category.setImage(savedName);
			}
		} catch (Exception e) {
			throw new RuntimeException("Image upload failed: " + e.getMessage(), e);
		}

		category.setCreatedAt(LocalDateTime.now());
		category.setUpdatedAt(LocalDateTime.now());

		categoryRepo.createCategory(category);
	}

	public void update(Category category, Integer parentId, MultipartFile imageFile, String oldCategoryOptionJson)
			throws Exception {

		// 🔹 Lấy category cũ trước khi update để biết categoryOption cũ
		Category existing = categoryRepo.findById(category.getCategoryId());
		if (existing == null) {
			throw new RuntimeException("Category does not exist.");
		}

		// Check if the new parent is a descendant of this category
		if (parentId != null && isDescendant(parentId, category.getCategoryId())) {
			throw new RuntimeException("Cannot assign a category as its own descendant.");
		}

		existing.setCategoryName(category.getCategoryName());
		existing.setDescription(category.getDescription());
		existing.setSortOrder(category.getSortOrder());
		existing.setStatus(category.getStatus());
		existing.setUpdatedAt(category.getUpdatedAt());

		// Parent category
		if (parentId == null || parentId == 0) {
			existing.setParentCategory(null);
		} else {
			existing.setParentCategory(parentId);
		}

		// New CategoryOption (JSON already set by controller)
		existing.setCategoryOption(category.getCategoryOption());

		// Handle image upload (if any) – keep original logic
		if (imageFile != null && !imageFile.isEmpty()) {
			String err = validateFile(imageFile);
			if (err != null) {
				throw new IllegalArgumentException(err);
			}
			String savedName = saveFile(imageFile);
			existing.setImage(savedName);
		}

		// 🔹 Save category first
		categoryRepo.updateCategory(existing); // or categoryRepo.update(existing), depending on method name

		// 🔹 If CategoryOption changed, sync ProductOption
		String newCategoryOptionJson = existing.getCategoryOption();
		if (!Objects.equals(oldCategoryOptionJson, newCategoryOptionJson)) {
			// ✅ Delegate to ProductService, NOT CategoryRepository
			productService.syncProductOptionsForCategory(existing.getCategoryId(), oldCategoryOptionJson,
					newCategoryOptionJson);
		}
	}

	public void delete(int id) {
		CategoryValidator.ValidationResult vr = categoryValidator.validateDelete(id);
		if (!vr.isOk()) {
			throw new IllegalArgumentException(vr.getMessage());
		}
		categoryRepo.deleteCategory(id);
	}

	public List<Category> findPaged(int page, int size, String keyword) {
		if (keyword == null || keyword.isEmpty()) {
			return categoryRepo.findAllPaged(page, size);
		} else {
			return categoryRepo.searchCategories(keyword, page, size);
		}
	}

	public int countTotal(String keyword) {
		if (keyword == null || keyword.isEmpty()) {
			return categoryRepo.getTotalCategories();
		} else {
			return categoryRepo.countSearchCategories(keyword);
		}
	}

	/** Helper method to check if the parent ID is a descendant of the category */
	public boolean isDescendant(int parentId, int categoryId) {
		Set<Integer> descendantIds = getDescendantIds(categoryId);
		return descendantIds.contains(parentId);
	}

	/** Get all descendant IDs (children, grandchildren, etc.) of a category */
	public Set<Integer> getDescendantIds(int categoryId) {
		if (categoryId <= 0)
			return Collections.emptySet();

		List<Category> all = categoryRepo.findAll();
		Map<Integer, List<Integer>> childrenMap = new HashMap<>();

		for (Category c : all) {
			if (c == null)
				continue;
			Integer pid = c.getParentCategory();
			if (pid == null)
				continue;
			childrenMap.computeIfAbsent(pid, k -> new ArrayList<>()).add(c.getCategoryId());
		}

		Set<Integer> descendants = new HashSet<>();
		Deque<Integer> stack = new ArrayDeque<>();
		stack.push(categoryId);

		while (!stack.isEmpty()) {
			Integer cur = stack.pop();
			List<Integer> kids = childrenMap.getOrDefault(cur, Collections.emptyList());
			for (Integer kid : kids) {
				if (descendants.add(kid)) { // add lần đầu
					stack.push(kid);
				}
			}
		}
		return descendants;
	}

	/** Helper method to check if a category has children */
	public boolean hasChildren(int categoryId) {
		if (categoryId <= 0)
			return false;
		Set<Integer> descendantIds = getDescendantIds(categoryId);
		return !descendantIds.isEmpty();
	}
}
