package projectSem4.com.model.repositories;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import projectSem4.com.dto.ProductViewHome;
import projectSem4.com.dto.TopProductDTO;
import projectSem4.com.model.entities.Product;
import projectSem4.com.model.modelViews.ProductCartView;
import projectSem4.com.model.modelViews.RefundView;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Repository
public class ProductRepository {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	// ================== RowMapper cho entity Product ==================
	private final RowMapper<Product> rowMapperForProduct = new RowMapper<Product>() {
		@Override
		public Product mapRow(ResultSet rs, int rowNum) throws SQLException {
			Product p = new Product();
			p.setProductId(rs.getInt("ProductID"));

			// ✅ FIX: ShopID có thể NULL => dùng getObject để không bị thành 0
			Integer shopId = (Integer) rs.getObject("ShopID");
			p.setShopId(shopId);

			p.setCategoryId(rs.getInt("CategoryID"));
			p.setImage(rs.getString("Image"));
			p.setProductName(rs.getString("ProductName"));
			p.setDescription(rs.getString("Description"));
			p.setProductOption(rs.getString("productOption")); // có thể null
			p.setStatus(rs.getInt("Status"));

			// ✅ FIX: tránh NPE nếu DB trả null
			Timestamp c = rs.getTimestamp("CreatedAt");
			Timestamp u = rs.getTimestamp("UpdatedAt");
			p.setCreatedAt(c != null ? c.toLocalDateTime() : null);
			p.setUpdatedAt(u != null ? u.toLocalDateTime() : null);

			return p;
		}
	};

	// ================== RowMapper cho ProductCartView (trang shop client)
	// ==================
	private final RowMapper<ProductCartView> rowMapperForProductCart = (rs, rowNum) -> {
		ProductCartView p = new ProductCartView();
		p.setProductID(rs.getInt("ProductID"));
		p.setProductName(rs.getString("ProductName"));
		p.setImage(rs.getString("Image"));

		BigDecimal minPrice = rs.getBigDecimal("MinPrice");
		BigDecimal maxPrice = rs.getBigDecimal("MaxPrice");
		BigDecimal flashSalePrice = null;
		try {
			flashSalePrice = rs.getBigDecimal("FlashSalePrice");
		} catch (SQLException ignored) {
		}

		p.setMinPrice(minPrice);
		p.setMaxPrice(maxPrice);
		p.setFlashSalePrice(flashSalePrice);

		Object avgObj = rs.getObject("AvgRating");
		Double avgRating = (avgObj != null) ? ((Number) avgObj).doubleValue() : null;
		Object soldObj = rs.getObject("SoldCount");
		Integer soldCount = (soldObj != null) ? ((Number) soldObj).intValue() : 0;

		p.setAvgRating(avgRating);
		p.setSoldCount(soldCount);

		return p;
	};

	// =========================================================
	// CREATE (flow 2 bước)
	// =========================================================
	public Integer createProductReturningId(Product p) {
		KeyHolder kh = new GeneratedKeyHolder();

		final boolean hasImage = p.getImage() != null && !p.getImage().isBlank();

		final String sqlWithImage = """
				INSERT INTO Products
				  (ShopID, CategoryID, Image, ProductName, Description, productOption, Status, CreatedAt, UpdatedAt)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				""";

		final String sqlNoImage = """
				INSERT INTO Products
				  (ShopID, CategoryID, ProductName, Description, productOption, Status, CreatedAt, UpdatedAt)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?)
				""";

		int affected;
		if (hasImage) {
			affected = jdbcTemplate.update(con -> {
				PreparedStatement ps = con.prepareStatement(sqlWithImage, Statement.RETURN_GENERATED_KEYS);
				int i = 1;

				if (p.getShopId() == null)
					ps.setNull(i++, Types.INTEGER);
				else
					ps.setInt(i++, p.getShopId());

				ps.setInt(i++, p.getCategoryId());
				ps.setString(i++, p.getImage());
				ps.setString(i++, p.getProductName());
				ps.setString(i++, p.getDescription());
				ps.setString(i++, p.getProductOption());
				ps.setInt(i++, p.getStatus());
				ps.setTimestamp(i++, Timestamp.valueOf(p.getCreatedAt()));
				ps.setTimestamp(i, Timestamp.valueOf(p.getUpdatedAt()));
				return ps;
			}, kh);
		} else {
			affected = jdbcTemplate.update(con -> {
				PreparedStatement ps = con.prepareStatement(sqlNoImage, Statement.RETURN_GENERATED_KEYS);
				int i = 1;

				if (p.getShopId() == null)
					ps.setNull(i++, Types.INTEGER);
				else
					ps.setInt(i++, p.getShopId());

				ps.setInt(i++, p.getCategoryId());
				ps.setString(i++, p.getProductName());
				ps.setString(i++, p.getDescription());
				ps.setString(i++, p.getProductOption());
				ps.setInt(i++, p.getStatus());
				ps.setTimestamp(i++, Timestamp.valueOf(p.getCreatedAt()));
				ps.setTimestamp(i, Timestamp.valueOf(p.getUpdatedAt()));
				return ps;
			}, kh);
		}

		if (affected > 0 && kh.getKey() != null) {
			Integer id = kh.getKey().intValue();
			p.setProductId(id);
			return id;
		}
		return null;
	}

	public String createProduct(Product p) {
		try {
			Integer id = createProductReturningId(p);
			return (id != null) ? "Tạo sản phẩm thành công!" : "Tạo sản phẩm thất bại!";
		} catch (Exception e) {
			System.err.println("Lỗi khi tạo sản phẩm: " + e.getMessage());
			return "Lỗi hệ thống khi tạo sản phẩm!";
		}
	}

	// =========================================================
	// UPDATE
	// =========================================================
	public String updateProduct(Product p) {
		try {
			int rows;

			if (p.getImage() == null) {
				String sql = """
						UPDATE Products
						   SET ShopID=?,
						       CategoryID=?,
						       ProductName=?,
						       Description=?,
						       productOption=?,
						       Status=?,
						       UpdatedAt=?
						 WHERE ProductID=?
						""";

				rows = jdbcTemplate.update(con -> {
					PreparedStatement ps = con.prepareStatement(sql);
					int i = 1;

					if (p.getShopId() == null)
						ps.setNull(i++, Types.INTEGER);
					else
						ps.setInt(i++, p.getShopId());

					ps.setInt(i++, p.getCategoryId());
					ps.setString(i++, p.getProductName());
					ps.setString(i++, p.getDescription());
					ps.setString(i++, p.getProductOption());
					ps.setInt(i++, p.getStatus());
					ps.setTimestamp(i++, Timestamp.valueOf(p.getUpdatedAt()));
					ps.setInt(i, p.getProductId());
					return ps;
				});

			} else {
				String sql = """
						UPDATE Products
						   SET ShopID=?,
						       CategoryID=?,
						       Image=?,
						       ProductName=?,
						       Description=?,
						       productOption=?,
						       Status=?,
						       UpdatedAt=?
						 WHERE ProductID=?
						""";

				rows = jdbcTemplate.update(con -> {
					PreparedStatement ps = con.prepareStatement(sql);
					int i = 1;

					if (p.getShopId() == null)
						ps.setNull(i++, Types.INTEGER);
					else
						ps.setInt(i++, p.getShopId());

					ps.setInt(i++, p.getCategoryId());
					ps.setString(i++, p.getImage());
					ps.setString(i++, p.getProductName());
					ps.setString(i++, p.getDescription());
					ps.setString(i++, p.getProductOption());
					ps.setInt(i++, p.getStatus());
					ps.setTimestamp(i++, Timestamp.valueOf(p.getUpdatedAt()));
					ps.setInt(i, p.getProductId());
					return ps;
				});
			}

			return rows > 0 ? "Cập nhật sản phẩm thành công!" : "Cập nhật sản phẩm thất bại!";
		} catch (Exception e) {
			System.err.println("Lỗi khi cập nhật sản phẩm: " + e.getMessage());
			return "Lỗi hệ thống khi cập nhật sản phẩm!";
		}
	}

	public int updateProductImage(int productId, String image) {
		String sql = "UPDATE Products SET Image = ?, UpdatedAt = SYSDATETIME() WHERE ProductID = ?";
		return jdbcTemplate.update(sql, image, productId);
	}

	public String deleteProduct(int id) {
		try {
			String sql = "DELETE FROM Products WHERE ProductID=?";
			int rows = jdbcTemplate.update(sql, id);
			return rows > 0 ? "Xóa sản phẩm thành công!" : "Xóa sản phẩm thất bại!";
		} catch (Exception e) {
			System.err.println("Lỗi khi xóa sản phẩm: " + e.getMessage());
			return "Lỗi hệ thống khi xóa sản phẩm!";
		}
	}

	public Product findById(int id) {
		try {
			String sql = "SELECT * FROM Products WHERE ProductID=?";
			List<Product> list = jdbcTemplate.query(sql, rowMapperForProduct, id);
			return list.isEmpty() ? null : list.get(0);
		} catch (Exception e) {
			System.err.println("Lỗi khi tìm sản phẩm ID=" + id + ": " + e.getMessage());
			return null;
		}
	}

	public List<Product> findAll() {
		try {
			String sql = "SELECT * FROM Products ORDER BY ProductID DESC";
			return jdbcTemplate.query(sql, rowMapperForProduct);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy tất cả sản phẩm: " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> findAllPaged(int page, int size) {
		try {
			int offset = (page - 1) * size;
			String sql = """
					SELECT * FROM Products
					ORDER BY ProductID DESC
					OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
					""";
			return jdbcTemplate.query(sql, rowMapperForProduct, offset, size);
		} catch (Exception e) {
			System.err.println("Lỗi khi phân trang sản phẩm: " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> searchProducts(String keyword, Integer categoryId, Integer shopId, int page, int size) {
		try {
			int offset = (page - 1) * size;
			String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";

			StringBuilder sql = new StringBuilder("""
					SELECT * FROM Products
					WHERE (ProductName LIKE ? OR Description LIKE ?)
					""");
			List<Object> args = new ArrayList<>();
			args.add(like);
			args.add(like);

			if (categoryId != null) {
				sql.append(" AND CategoryID = ?");
				args.add(categoryId);
			}
			if (shopId != null) {
				sql.append(" AND ShopID = ?");
				args.add(shopId);
			}

			sql.append(" ORDER BY ProductID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");
			args.add(offset);
			args.add(size);

			return jdbcTemplate.query(sql.toString(), rowMapperForProduct, args.toArray());
		} catch (Exception e) {
			System.err.println("Lỗi khi tìm kiếm sản phẩm: " + e.getMessage());
			return List.of();
		}
	}

	public int getTotalProducts() {
		try {
			String sql = "SELECT COUNT(*) FROM Products";
			return jdbcTemplate.queryForObject(sql, Integer.class);
		} catch (Exception e) {
			System.err.println("Lỗi khi đếm sản phẩm: " + e.getMessage());
			return 0;
		}
	}

	public int countSearchProducts(String keyword, Integer categoryId, Integer shopId) {
		try {
			String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";

			StringBuilder sql = new StringBuilder("""
					SELECT COUNT(*) FROM Products
					WHERE (ProductName LIKE ? OR Description LIKE ?)
					""");
			List<Object> args = new ArrayList<>();
			args.add(like);
			args.add(like);

			if (categoryId != null) {
				sql.append(" AND CategoryID = ?");
				args.add(categoryId);
			}
			if (shopId != null) {
				sql.append(" AND ShopID = ?");
				args.add(shopId);
			}

			return jdbcTemplate.queryForObject(sql.toString(), Integer.class, args.toArray());
		} catch (Exception e) {
			System.err.println("Lỗi khi đếm kết quả tìm kiếm sản phẩm: " + e.getMessage());
			return 0;
		}
	}

	public boolean existsNameInShop(int shopId, String normalizedLowerName, Integer excludeProductId) {
		try {
			String sql = """
					SELECT 1
					FROM Products
					WHERE ShopID = ?
					  AND LOWER(LTRIM(RTRIM(ProductName))) = ?
					  AND (? IS NULL OR ProductID <> ?)
					""";
			List<Integer> rs = jdbcTemplate.query(sql, (r, i) -> 1, shopId, normalizedLowerName, excludeProductId,
					excludeProductId);
			return !rs.isEmpty();
		} catch (Exception e) {
			System.err.println("Lỗi khi kiểm tra tên sản phẩm trùng trong shop: " + e.getMessage());
			return false;
		}
	}

	public Integer getCategoryId(int productId) {
		try {
			String sql = "SELECT CategoryID FROM Products WHERE ProductID = ?";
			return jdbcTemplate.queryForObject(sql, Integer.class, productId);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy CategoryID cho ProductID=" + productId + ": " + e.getMessage());
			return null;
		}
	}

	public int updateProductOption(int productId, String productOption) {
		final String sql = "UPDATE Products SET productOption = ?, UpdatedAt = SYSDATETIME() WHERE ProductID = ?";
		return jdbcTemplate.update(con -> {
			PreparedStatement ps = con.prepareStatement(sql);
			if (productOption == null)
				ps.setNull(1, Types.NVARCHAR);
			else
				ps.setString(1, productOption);
			ps.setInt(2, productId);
			return ps;
		});
	}

	public int updateVariantConfig(int productId, String variantConfigJson) {
		final String sqlVariantConfigPascal = "UPDATE Products SET VariantConfig = ?, UpdatedAt = SYSDATETIME() WHERE ProductID = ?";
		try {
			return jdbcTemplate.update(con -> {
				PreparedStatement ps = con.prepareStatement(sqlVariantConfigPascal);
				if (variantConfigJson == null)
					ps.setNull(1, Types.NVARCHAR);
				else
					ps.setString(1, variantConfigJson);
				ps.setInt(2, productId);
				return ps;
			});
		} catch (Exception ignoreIfColumnNotExists) {
		}

		final String sqlVariantConfigSnake = "UPDATE Products SET variant_config = ?, UpdatedAt = SYSDATETIME() WHERE ProductID = ?";
		try {
			return jdbcTemplate.update(con -> {
				PreparedStatement ps = con.prepareStatement(sqlVariantConfigSnake);
				if (variantConfigJson == null)
					ps.setNull(1, Types.NVARCHAR);
				else
					ps.setString(1, variantConfigJson);
				ps.setInt(2, productId);
				return ps;
			});
		} catch (Exception ignoreIfColumnNotExists) {
		}

		final String sqlFallback = "UPDATE Products SET productOption = ?, UpdatedAt = SYSDATETIME() WHERE ProductID = ?";
		return jdbcTemplate.update(con -> {
			PreparedStatement ps = con.prepareStatement(sqlFallback);
			if (variantConfigJson == null)
				ps.setNull(1, Types.NVARCHAR);
			else
				ps.setString(1, variantConfigJson);
			ps.setInt(2, productId);
			return ps;
		});
	}

	public List<Product> findByCategoryPagedSorted(int categoryId, int page, int size, String sortKey) {
		try {
			int offset = Math.max(0, (page - 1) * size);

			String orderBy;
			switch (sortKey == null ? "" : sortKey) {
			case "name_az" -> orderBy = "ProductName ASC";
			case "price_low_high" -> orderBy = "Price ASC";
			case "price_high_low" -> orderBy = "Price DESC";
			case "latest" -> orderBy = "CreatedAt DESC";
			default -> orderBy = "ProductID DESC";
			}

			String sql = """
					SELECT * FROM Products
					WHERE CategoryID = ?
					ORDER BY %s
					OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
					""".formatted(orderBy);

			return jdbcTemplate.query(sql, rowMapperForProduct, categoryId, offset, size);
		} catch (Exception e) {
			System.err.println("Lỗi findByCategoryPagedSorted: " + e.getMessage());
			return List.of();
		}
	}

	public int countByCategoryId(int categoryId) {
		try {
			String sql = "SELECT COUNT(*) FROM Products WHERE CategoryID = ? AND Status = 1";
			Integer v = jdbcTemplate.queryForObject(sql, Integer.class, categoryId);
			return (v == null) ? 0 : v;
		} catch (Exception e) {
			System.err.println("Lỗi countByCategoryId: " + e.getMessage());
			return 0;
		}
	}

	// ✅ NEW: đếm category nhưng loại trừ shop đang login (chỉ đếm “thấy được”)
	public int countByCategoryIdExcludeShop(Integer categoryId, Integer excludeShopId) {
		if (categoryId == null)
			return 0;

		try {
			if (excludeShopId == null) {
				String sql = "SELECT COUNT(*) FROM Products WHERE CategoryID = ? AND Status = 1";
				Integer v = jdbcTemplate.queryForObject(sql, Integer.class, categoryId);
				return (v == null) ? 0 : v;
			}

			String sql = """
					SELECT COUNT(*)
					FROM Products
					WHERE CategoryID = ?
					  AND Status = 1
					  AND (ShopID IS NULL OR ShopID <> ?)
					""";
			Integer v = jdbcTemplate.queryForObject(sql, Integer.class, categoryId, excludeShopId);
			return (v == null) ? 0 : v;

		} catch (Exception e) {
			System.err.println("Lỗi countByCategoryIdExcludeShop: " + e.getMessage());
			return 0;
		}
	}

	public List<Product> findByCategoryId(int categoryId) {
		try {
			String sql = """
					SELECT * FROM Products
					WHERE CategoryID = ?
					  AND Status = 1
					ORDER BY ProductID DESC
					""";
			return jdbcTemplate.query(sql, rowMapperForProduct, categoryId);
		} catch (Exception e) {
			System.err.println("Lỗi findByCategoryId: " + e.getMessage());
			return List.of();
		}
	}

	public int countByCategoryIdsAndKeyword(List<Integer> categoryIds, String keyword) {
		if (categoryIds == null || categoryIds.isEmpty())
			return 0;

		String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
		String inPlaceholders = categoryIds.stream().map(id -> "?").collect(Collectors.joining(","));

		String sql = """
				SELECT COUNT(*) FROM Products
				WHERE Status = 1
				  AND (ProductName LIKE ? OR Description LIKE ?)
				  AND CategoryID IN (""" + inPlaceholders + """
				)
				""";

		List<Object> args = new ArrayList<>();
		args.add(like);
		args.add(like);
		args.addAll(categoryIds);

		try {
			Integer v = jdbcTemplate.queryForObject(sql, Integer.class, args.toArray());
			return (v == null) ? 0 : v;
		} catch (Exception e) {
			System.err.println("Lỗi countByCategoryIdsAndKeyword: " + e.getMessage());
			return 0;
		}
	}

	// ✅ NEW: count theo categoryIds+keyword nhưng loại trừ shop đang login
	public int countByCategoryIdsAndKeywordExcludeShop(List<Integer> categoryIds, String keyword,
			Integer excludeShopId) {
		if (categoryIds == null || categoryIds.isEmpty())
			return 0;

		String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
		String inPlaceholders = categoryIds.stream().map(id -> "?").collect(Collectors.joining(","));

		StringBuilder sql = new StringBuilder();
		sql.append("SELECT COUNT(*) FROM Products WHERE Status = 1 ");
		sql.append(" AND (ProductName LIKE ? OR Description LIKE ?) ");
		sql.append(" AND CategoryID IN (").append(inPlaceholders).append(") ");

		List<Object> args = new ArrayList<>();
		args.add(like);
		args.add(like);
		args.addAll(categoryIds);

		if (excludeShopId != null) {
			sql.append(" AND (ShopID IS NULL OR ShopID <> ?) ");
			args.add(excludeShopId);
		}

		try {
			Integer v = jdbcTemplate.queryForObject(sql.toString(), Integer.class, args.toArray());
			return (v == null) ? 0 : v;
		} catch (Exception e) {
			System.err.println("Lỗi countByCategoryIdsAndKeywordExcludeShop: " + e.getMessage());
			return 0;
		}
	}

	public List<Product> findByCategoryIdsAndKeywordPagedSorted(List<Integer> categoryIds, String keyword, int page,
			int size, String sortKey) {
		if (categoryIds == null || categoryIds.isEmpty()) {
			return List.of();
		}

		int safePage = Math.max(1, page);
		int safeSize = Math.max(1, size);
		int offset = (safePage - 1) * safeSize;

		String kw = (keyword == null) ? "" : keyword.trim();
		String like = "%" + kw + "%";

		String orderBy;
		String sk = (sortKey == null) ? "" : sortKey.trim();
		switch (sk) {
		case "name_az" -> orderBy = "ProductName ASC";
		case "latest" -> orderBy = "CreatedAt DESC";
		case "price_low_high" -> orderBy = "ProductID DESC";
		case "price_high_low" -> orderBy = "ProductID DESC";
		default -> orderBy = "ProductID DESC";
		}

		String inPlaceholders = categoryIds.stream().map(x -> "?").collect(Collectors.joining(","));

		String sql = "SELECT * FROM Products\n" + "WHERE Status = 1\n"
				+ "  AND (ProductName LIKE ? OR Description LIKE ?)\n" + "  AND CategoryID IN (" + inPlaceholders
				+ ")\n" + "ORDER BY " + orderBy + "\n" + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

		List<Object> args = new ArrayList<>();
		args.add(like);
		args.add(like);
		args.addAll(categoryIds);
		args.add(offset);
		args.add(safeSize);

		try {
			return jdbcTemplate.query(sql, rowMapperForProduct, args.toArray());
		} catch (Exception e) {
			System.err.println("Lỗi findByCategoryIdsAndKeywordPagedSorted: " + e.getMessage());
			return List.of();
		}
	}

	// ✅ NEW: find theo categoryIds+keyword+page nhưng loại trừ shop đang login
	public List<Product> findByCategoryIdsAndKeywordPagedSortedExcludeShop(List<Integer> categoryIds, String keyword,
			int page, int size, String sortKey, Integer excludeShopId) {
		if (categoryIds == null || categoryIds.isEmpty())
			return List.of();

		int safePage = Math.max(1, page);
		int safeSize = Math.max(1, size);
		int offset = (safePage - 1) * safeSize;

		String kw = (keyword == null) ? "" : keyword.trim();
		String like = "%" + kw + "%";

		String orderBy;
		String sk = (sortKey == null) ? "" : sortKey.trim();
		switch (sk) {
		case "name_az" -> orderBy = "ProductName ASC";
		case "latest" -> orderBy = "CreatedAt DESC";
		default -> orderBy = "ProductID DESC";
		}

		String inPlaceholders = categoryIds.stream().map(x -> "?").collect(Collectors.joining(","));

		StringBuilder sql = new StringBuilder();
		sql.append("SELECT * FROM Products ");
		sql.append("WHERE Status = 1 ");
		sql.append(" AND (ProductName LIKE ? OR Description LIKE ?) ");
		sql.append(" AND CategoryID IN (").append(inPlaceholders).append(") ");

		List<Object> args = new ArrayList<>();
		args.add(like);
		args.add(like);
		args.addAll(categoryIds);

		if (excludeShopId != null) {
			sql.append(" AND (ShopID IS NULL OR ShopID <> ?) ");
			args.add(excludeShopId);
		}

		sql.append(" ORDER BY ").append(orderBy);
		sql.append(" OFFSET ? ROWS FETCH NEXT ? ROWS ONLY ");
		args.add(offset);
		args.add(safeSize);

		try {
			return jdbcTemplate.query(sql.toString(), rowMapperForProduct, args.toArray());
		} catch (Exception e) {
			System.err.println("Lỗi findByCategoryIdsAndKeywordPagedSortedExcludeShop: " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> findByShopId(Integer shopId) {
		try {
			String sql = """
					SELECT * FROM Products
					WHERE ShopID = ?
					ORDER BY ProductID DESC
					""";
			return jdbcTemplate.query(sql, rowMapperForProduct, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi khi lấy sản phẩm theo ShopID=" + shopId + ": " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> searchProductsWithLimit(Integer shopId, String keyword, int limit) {
		String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";

		StringBuilder sql = new StringBuilder("""
				SELECT TOP (?) *
				FROM Products
				WHERE (ProductName LIKE ? OR Description LIKE ?)
				""");

		List<Object> args = new ArrayList<>();
		args.add(limit);
		args.add(like);
		args.add(like);

		if (shopId != null && shopId > 0) {
			sql.append(" AND ShopID = ?");
			args.add(shopId);
		}

		sql.append(" ORDER BY ProductID DESC");

		try {
			return jdbcTemplate.query(sql.toString(), rowMapperForProduct, args.toArray());
		} catch (Exception e) {
			System.err.println("Lỗi searchProductsWithLimit: " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> findByProductNameContainingIgnoreCase(String keyword) {
		try {
			String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
			String sql = """
					SELECT * FROM Products
					WHERE LOWER(ProductName) LIKE LOWER(?)
					ORDER BY ProductID DESC
					""";
			return jdbcTemplate.query(sql, rowMapperForProduct, like);
		} catch (Exception e) {
			System.err.println("Lỗi findByProductNameContainingIgnoreCase: " + e.getMessage());
			return List.of();
		}
	}

	public int countByShopId(Integer shopId) {
		if (shopId == null)
			return 0;
		try {
			String sql = "SELECT COUNT(*) FROM Products WHERE ShopID = ?";
			return jdbcTemplate.queryForObject(sql, Integer.class, shopId);
		} catch (Exception e) {
			System.err.println("Lỗi countByShopId shopId=" + shopId + ": " + e.getMessage());
			return 0;
		}
	}

	// ================== HÀM CHO TRANG SHOP CLIENT ==================
	public Map<String, Object> findProductsForShopClient(int shopId, int page, int size, String search, String sortBy) {
		Map<String, Object> res = new HashMap<>();
		try {
			int safePage = Math.max(0, page);
			int safeSize = size <= 0 ? 24 : size;
			int offset = safePage * safeSize;

			String keyword = (search == null ? "" : search.trim());
			boolean hasSearch = !keyword.isEmpty();
			String like = "%" + keyword + "%";

			StringBuilder countSql = new StringBuilder("""
					SELECT COUNT(DISTINCT p.ProductID)
					FROM Products p
					WHERE p.ShopID = ?
					  AND p.Status = 1
					""");

			List<Object> countArgs = new ArrayList<>();
			countArgs.add(shopId);

			if (hasSearch) {
				countSql.append(" AND (p.ProductName LIKE ? OR p.Description LIKE ?)");
				countArgs.add(like);
				countArgs.add(like);
			}

			int totalProducts = jdbcTemplate.queryForObject(countSql.toString(), Integer.class, countArgs.toArray());
			int totalPages = (int) Math.ceil(totalProducts / (double) safeSize);

			if (totalProducts == 0) {
				res.put("products", List.of());
				res.put("totalProducts", 0);
				res.put("totalPages", 0);
				return res;
			}

			String orderBy;
			switch (sortBy == null ? "" : sortBy) {
			case "newest" -> orderBy = "p.CreatedAt DESC";
			case "best_selling", "popular" -> orderBy = "SoldCount DESC";
			case "price_asc" -> orderBy = "MinPrice ASC";
			case "price_desc" -> orderBy = "MinPrice DESC";
			default -> orderBy = "p.ProductID DESC";
			}

			StringBuilder dataSql = new StringBuilder("""
					SELECT
					    p.ProductID,
					    p.ProductName,
					    p.Image,
					    NULL AS MinPrice,
					    NULL AS MaxPrice,
					    NULL AS FlashSalePrice,
					    NULL AS AvgRating,
					    0    AS SoldCount
					FROM Products p
					WHERE p.ShopID = ?
					  AND p.Status = 1
					""");

			List<Object> dataArgs = new ArrayList<>();
			dataArgs.add(shopId);

			if (hasSearch) {
				dataSql.append(" AND (p.ProductName LIKE ? OR p.Description LIKE ?)");
				dataArgs.add(like);
				dataArgs.add(like);
			}

			dataSql.append("""
					GROUP BY p.ProductID, p.ProductName, p.Image
					""");

			dataSql.append(" ORDER BY ").append(orderBy);
			dataArgs.add(offset);
			dataArgs.add(safeSize);

			dataSql.append(" OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");

			List<ProductCartView> products = jdbcTemplate.query(dataSql.toString(), rowMapperForProductCart,
					dataArgs.toArray());

			res.put("products", products);
			res.put("totalProducts", totalProducts);
			res.put("totalPages", totalPages);
			return res;

		} catch (Exception e) {
			System.err.println("Lỗi findProductsForShopClient: " + e.getMessage());
			res.put("products", List.of());
			res.put("totalProducts", 0);
			res.put("totalPages", 0);
			return res;
		}
	}

	public List<Product> findAdminFiltered(Integer shopId, String keyword, Integer categoryId, String status,
			Double minPrice, Double maxPrice, Integer month, int offset, int size) {

		StringBuilder sql = new StringBuilder("""
				SELECT DISTINCT p.*
				FROM Products p
				LEFT JOIN ProductVariants v ON p.ProductID = v.ProductID
				WHERE 1 = 1
				""");

		List<Object> params = new ArrayList<>();

		if (shopId != null) {
			if (shopId == 0) {
				sql.append(" AND (p.ShopID IS NULL OR p.ShopID <= 0) ");
			} else if (shopId > 0) {
				sql.append(" AND p.ShopID = ? ");
				params.add(shopId);
			}
		}

		if (keyword != null && !keyword.isBlank()) {
			String like = "%" + keyword.trim() + "%";
			sql.append(" AND (p.ProductName LIKE ? OR p.Description LIKE ? OR v.SKU LIKE ?) ");
			params.add(like);
			params.add(like);
			params.add(like);
		}

		if (categoryId != null) {
			sql.append(" AND p.CategoryID = ? ");
			params.add(categoryId);
		}

		if ("active".equalsIgnoreCase(status)) {
			sql.append(" AND p.Status = 1 ");
		} else if ("inactive".equalsIgnoreCase(status)) {
			sql.append(" AND p.Status = 0 ");
		}

		if (minPrice != null) {
			sql.append(" AND v.Price >= ? ");
			params.add(minPrice);
		}
		if (maxPrice != null) {
			sql.append(" AND v.Price <= ? ");
			params.add(maxPrice);
		}

		if (month != null && month >= 1 && month <= 12) {
			sql.append(" AND MONTH(p.CreatedAt) = ? ");
			params.add(month);
		}

		sql.append(" ORDER BY p.ProductID DESC ");
		sql.append(" OFFSET ? ROWS FETCH NEXT ? ROWS ONLY ");

		params.add(offset);
		params.add(size);

		return jdbcTemplate.query(sql.toString(), rowMapperForProduct, params.toArray());
	}

	public int countAdminFiltered(Integer shopId, String keyword, Integer categoryId, String status, Double minPrice,
			Double maxPrice, Integer month) {

		StringBuilder sql = new StringBuilder("""
				SELECT COUNT(DISTINCT p.ProductID)
				  FROM Products p
				  LEFT JOIN ProductVariants v ON p.ProductID = v.ProductID
				 WHERE 1 = 1
				""");

		List<Object> params = new ArrayList<>();

		if (shopId != null) {
			sql.append(" AND p.ShopID = ? ");
			params.add(shopId);
		}

		if (keyword != null && !keyword.isBlank()) {
			String like = "%" + keyword + "%";
			sql.append(" AND (p.ProductName LIKE ? OR p.Description LIKE ? OR v.SKU LIKE ?) ");
			params.add(like);
			params.add(like);
			params.add(like);
		}

		if (categoryId != null) {
			sql.append(" AND p.CategoryID = ? ");
			params.add(categoryId);
		}

		if ("active".equalsIgnoreCase(status)) {
			sql.append(" AND p.Status = 1 ");
		} else if ("inactive".equalsIgnoreCase(status)) {
			sql.append(" AND p.Status = 0 ");
		}

		if (minPrice != null) {
			sql.append(" AND v.Price >= ? ");
			params.add(minPrice);
		}
		if (maxPrice != null) {
			sql.append(" AND v.Price <= ? ");
			params.add(maxPrice);
		}

		if (month != null && month >= 1 && month <= 12) {
			sql.append(" AND MONTH(p.CreatedAt) = ? ");
			params.add(month);
		}

		Integer total = jdbcTemplate.queryForObject(sql.toString(), Integer.class, params.toArray());
		return (total == null ? 0 : total);
	}

	public List<Product> findByCategoryId(Integer categoryId) {
		try {
			String sql = "SELECT * FROM Products WHERE CategoryID = ?";
			return jdbcTemplate.query(sql, rowMapperForProduct, categoryId);
		} catch (Exception e) {
			e.printStackTrace();
			return Collections.emptyList();
		}
	}

	public List<Product> findAdminFiltered(Integer shopId, String keyword, Integer categoryId, String status,
			Double minPrice, Double maxPrice, int offset, int size) {
		return findAdminFiltered(shopId, keyword, categoryId, status, minPrice, maxPrice, null, offset, size);
	}

	public int countAdminFiltered(Integer shopId, String keyword, Integer categoryId, String status, Double minPrice,
			Double maxPrice) {
		return countAdminFiltered(shopId, keyword, categoryId, status, minPrice, maxPrice, null);
	}

	public List<TopProductDTO> findTopSellingProducts(int limit) {
		String sql = "SELECT TOP(?) " + "    p.ProductID, " + "    p.ProductName, " + "    s.ShopName, "
				+ "    SUM(CASE " + "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "        ELSE 0 "
				+ "    END) as SoldQuantity, " + "    SUM(CASE "
				+ "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        ELSE 0 " + "    END) as Revenue " + "FROM InventoryLogs il "
				+ "INNER JOIN ProductVariants pv ON il.VariantID = pv.VariantID "
				+ "INNER JOIN Products p ON pv.ProductID = p.ProductID " + "INNER JOIN Shops s ON p.ShopID = s.ShopID "
				+ "WHERE il.LogType IN ('EXPORT', 'RETURN') " + "GROUP BY p.ProductID, p.ProductName, s.ShopName "
				+ "HAVING SUM(CASE " + "    WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "    WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "    ELSE 0 " + "END) > 0 "
				+ "ORDER BY SoldQuantity DESC";

		return jdbcTemplate.query(sql, new TopProductRowMapper(), limit);
	}

	public List<TopProductDTO> findTopSellingProductsByDateRange(int limit, LocalDateTime startDate,
			LocalDateTime endDate) {
		String sql = "SELECT TOP(?) " + "    p.ProductID, " + "    p.ProductName, " + "    s.ShopName, "
				+ "    SUM(CASE " + "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "        ELSE 0 "
				+ "    END) as SoldQuantity, " + "    SUM(CASE "
				+ "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        ELSE 0 " + "    END) as Revenue " + "FROM InventoryLogs il "
				+ "INNER JOIN ProductVariants pv ON il.VariantID = pv.VariantID "
				+ "INNER JOIN Products p ON pv.ProductID = p.ProductID " + "INNER JOIN Shops s ON p.ShopID = s.ShopID "
				+ "WHERE il.LogType IN ('EXPORT', 'RETURN') " + "AND il.CreatedAt BETWEEN ? AND ? "
				+ "GROUP BY p.ProductID, p.ProductName, s.ShopName " + "HAVING SUM(CASE "
				+ "    WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "    WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "    ELSE 0 " + "END) > 0 "
				+ "ORDER BY SoldQuantity DESC";

		return jdbcTemplate.query(sql, new TopProductRowMapper(), limit, startDate, endDate);
	}

	public List<TopProductDTO> findTopSellingProductsByShop(int shopId, int limit) {
		String sql = "SELECT TOP(?) " + "    p.ProductID, " + "    p.ProductName, " + "    s.ShopName, "
				+ "    SUM(CASE " + "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "        ELSE 0 "
				+ "    END) as SoldQuantity, " + "    SUM(CASE "
				+ "        WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) * ISNULL(il.UnitCost, pv.Price) "
				+ "        ELSE 0 " + "    END) as Revenue " + "FROM InventoryLogs il "
				+ "INNER JOIN ProductVariants pv ON il.VariantID = pv.VariantID "
				+ "INNER JOIN Products p ON pv.ProductID = p.ProductID " + "INNER JOIN Shops s ON p.ShopID = s.ShopID "
				+ "WHERE il.LogType IN ('EXPORT', 'RETURN') " + "AND p.ShopID = ? "
				+ "GROUP BY p.ProductID, p.ProductName, s.ShopName " + "HAVING SUM(CASE "
				+ "    WHEN il.LogType = 'EXPORT' THEN ABS(il.Quantity) "
				+ "    WHEN il.LogType = 'RETURN' THEN -ABS(il.Quantity) " + "    ELSE 0 " + "END) > 0 "
				+ "ORDER BY SoldQuantity DESC";

		return jdbcTemplate.query(sql, new TopProductRowMapper(), limit, shopId);
	}

	public List<TopProductDTO> findSlowMovingProducts(int limit) {
		String sql = "SELECT TOP(?) " + "    p.ProductID, " + "    p.ProductName, " + "    s.ShopName, "
				+ "    ISNULL(SUM(ABS(il.Quantity)), 0) as SoldQuantity, "
				+ "    ISNULL(SUM(ABS(il.Quantity) * il.UnitCost), 0) as Revenue " + "FROM Products p "
				+ "INNER JOIN Shops s ON p.ShopID = s.ShopID "
				+ "INNER JOIN ProductVariants pv ON p.ProductID = pv.ProductID "
				+ "LEFT JOIN InventoryLogs il ON pv.VariantID = il.VariantID AND il.LogType = 'EXPORT' "
				+ "WHERE p.Status = 1 " + "GROUP BY p.ProductID, p.ProductName, s.ShopName "
				+ "ORDER BY SoldQuantity ASC";

		return jdbcTemplate.query(sql, new TopProductRowMapper(), limit);
	}

	// Thống kê tồn kho theo LogType
	public List<Object[]> getInventoryStatsByLogType() {
		String sql = "SELECT " + "    il.LogType, " + "    COUNT(DISTINCT il.VariantID) as VariantCount, "
				+ "    SUM(ABS(il.Quantity)) as TotalQuantity, "
				+ "    SUM(ABS(il.Quantity) * ISNULL(il.UnitCost, 0)) as TotalValue " + "FROM InventoryLogs il "
				+ "GROUP BY il.LogType " + "ORDER BY TotalQuantity DESC";

		return jdbcTemplate.query(sql, (rs, rowNum) -> new Object[] { rs.getString("LogType"),
				rs.getInt("VariantCount"), rs.getInt("TotalQuantity"), rs.getDouble("TotalValue") });
	}

	// Đếm tổng sản phẩm đang hoạt động
	public Long countActiveProducts() {
		String sql = "SELECT COUNT(*) FROM Products WHERE Status = 1";
		return jdbcTemplate.queryForObject(sql, Long.class);
	}

	// RowMapper cho TopProductDTO
	private static class TopProductRowMapper implements RowMapper<TopProductDTO> {
		@Override
		public TopProductDTO mapRow(ResultSet rs, int rowNum) throws SQLException {
			TopProductDTO dto = new TopProductDTO();
			dto.setProductId(rs.getInt("ProductID"));
			dto.setProductName(rs.getString("ProductName"));
			dto.setShopName(rs.getString("ShopName"));
			dto.setSoldQuantity(rs.getInt("SoldQuantity"));
			dto.setRevenue(rs.getDouble("Revenue"));
			return dto;
		}
	}

	// ✅ Check trùng tên theo shop (shopId null = sàn) và loại trừ chính productId
	public boolean existsNameInShopExceptId(Integer shopId, String productName, Integer excludeProductId) {
		try {
			if (productName == null || productName.isBlank())
				return false;

			String normalized = productName.trim().toLowerCase();

			String sql;
			List<Object> args = new ArrayList<>();

			if (shopId == null) {
				// ✅ Sàn: ShopID IS NULL hoặc <=0
				sql = """
						SELECT 1
						FROM Products
						WHERE (ShopID IS NULL OR ShopID <= 0)
						  AND LOWER(LTRIM(RTRIM(ProductName))) = ?
						  AND (? IS NULL OR ProductID <> ?)
						""";
				args.add(normalized);
				args.add(excludeProductId);
				args.add(excludeProductId);
			} else {
				// ✅ Shop thường
				sql = """
						SELECT 1
						FROM Products
						WHERE ShopID = ?
						  AND LOWER(LTRIM(RTRIM(ProductName))) = ?
						  AND (? IS NULL OR ProductID <> ?)
						""";
				args.add(shopId);
				args.add(normalized);
				args.add(excludeProductId);
				args.add(excludeProductId);
			}

			List<Integer> rs = jdbcTemplate.query(sql, (r, i) -> 1, args.toArray());
			return !rs.isEmpty();
		} catch (Exception e) {
			System.err.println("existsNameInShopExceptId error: " + e.getMessage());
			return false;
		}
	}

	// ✅ Update nhanh: ProductName + Image + UpdatedAt
	public int updateBasic(Integer productId, String productName, String image, LocalDateTime updatedAt) {
		String sql = """
				UPDATE Products
				   SET ProductName = ?,
				       Image = ?,
				       UpdatedAt = ?
				 WHERE ProductID = ?
				""";
		return jdbcTemplate.update(con -> {
			PreparedStatement ps = con.prepareStatement(sql);
			ps.setString(1, productName);

			if (image == null)
				ps.setNull(2, Types.NVARCHAR);
			else
				ps.setString(2, image);

			ps.setTimestamp(3, Timestamp.valueOf(updatedAt != null ? updatedAt : LocalDateTime.now()));
			ps.setInt(4, productId);
			return ps;
		});
	}

	// ===================== ✅ SOFT DELETE PRODUCT =====================
	// Ẩn sản phẩm: Status = 0, UpdatedAt = now
	public int softDeleteById(Integer productId, LocalDateTime updatedAt) {
		String sql = """
				UPDATE Products
				   SET Status = 0,
				       UpdatedAt = ?
				 WHERE ProductID = ?
				""";
		Timestamp ts = Timestamp.valueOf(updatedAt != null ? updatedAt : LocalDateTime.now());
		return jdbcTemplate.update(sql, ts, productId);
	}

	// ===================== ✅ HARD DELETE (SINGLE) - RETURN ROWS
	// =====================
	// ===================== ✅ HARD DELETE (PRODUCT) =====================
	// Xóa vĩnh viễn 1 product theo ProductID
	// Lưu ý: sẽ lỗi nếu còn FK trỏ tới Products (OrderItems, InventoryLogs,
	// FlashSaleItems,...)
	public int hardDeleteById(Integer productId) {
		try {
			if (productId == null || productId <= 0)
				return 0;

			String sql = "DELETE FROM Products WHERE ProductID = ?";
			return jdbcTemplate.update(sql, productId);

		} catch (Exception e) {
			System.err.println("Lỗi khi HARD DELETE product ProductID=" + productId + ": " + e.getMessage());
			return 0;
		}
	}

	public boolean isInactive(Integer productId) {
		try {
			String sql = "SELECT COUNT(*) FROM Products WHERE ProductID = ? AND Status = 0";
			Integer c = jdbcTemplate.queryForObject(sql, Integer.class, productId);
			return c != null && c > 0;
		} catch (Exception e) {
			return false;
		}
	}

	public Map<String, Object> getProductForMb(int pageSize, int pageNumber) {
    	Map<String, Object> res = new HashMap<>();
    	try {
			SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
					.withProcedureName("sp_GetHomeProductsPaging")
					.returningResultSet("products", ProductViewMobileMapper)
                    .declareParameters(
                            new SqlParameter("PageIndex", Types.INTEGER),
                            new SqlParameter("PageSize", Types.INTEGER),
                            new SqlOutParameter("TotalPages", Types.INTEGER),
                            new SqlOutParameter("TotalRows", Types.INTEGER)
                    );
			 MapSqlParameterSource params = new MapSqlParameterSource()
	                    .addValue("PageIndex", pageNumber)
	                    .addValue("PageSize", pageSize);

			 Map<String, Object> result = call.execute(params);

	            @SuppressWarnings("unchecked")
	            List<RefundView> products = (List<RefundView>) result.get("products");

	            res.put("products", products);
	            res.put("totalRows", result.get("TotalRows"));
	            res.put("totalPages", result.get("TotalPages"));
	            res.put("page", pageNumber);
    		return res;
		} catch (Exception e) {
			// TODO: handle exception
			res.put("refunds", "");
            res.put("totalRows", 0);
            res.put("totalPages", 0);
            res.put("page", pageNumber);
			e.printStackTrace();
			return res;
		}
    	
    }
    
    private final RowMapper<ProductViewHome> ProductViewMobileMapper = new RowMapper<ProductViewHome>() {
    	@Override
        public ProductViewHome mapRow(ResultSet rs, int rowNum) throws SQLException {
        	ProductViewHome dto = new ProductViewHome();
            dto.setProductId(rs.getInt("ProductID"));
            dto.setProductName(rs.getString("ProductName"));
            dto.setCategoryID(rs.getInt("CategoryID"));
            dto.setDisplayPrice(rs.getDouble("DisplayPrice"));
            dto.setImage(rs.getString("Image"));
            dto.setMaxDiscountPercent(rs.getInt("MaxDiscountPercent"));
            dto.setIsFlashSale(rs.getBoolean("IsFlashSale"));
            dto.setOriginalPrice(rs.getDouble("OriginalPrice"));
            dto.setShopID(rs.getInt("ShopID"));
            return dto;
        }
	};
	
    /**
     * Đếm số sản phẩm theo trạng thái
     */
    public int countByShopIdAndStatus(Integer shopId, Integer status) {
        String sql = "SELECT COUNT(*) FROM Products WHERE ShopID = ? AND Status = ?";
        try {
            Integer count = jdbcTemplate.queryForObject(sql, Integer.class, shopId, status);
            return count != null ? count : 0;
        } catch (DataAccessException e) {
            return 0;
        }
    }
    
    public Map<String, Object> findProductCardById(Integer productId) {
	    String sql = """
	        SELECT 
	            p.ProductID,
	            p.ProductName,
	            p.Image,
	            MIN(v.Price) AS MinPrice,
	            MAX(v.Price) AS MaxPrice
	        FROM Products p
	        LEFT JOIN ProductVariants v ON v.ProductID = p.ProductID
	        WHERE p.ProductID = ?
	        GROUP BY p.ProductID, p.ProductName, p.Image
	    """;

	    return jdbcTemplate.query(sql, rs -> {
	        if (!rs.next()) return null;

	        Map<String, Object> m = new java.util.HashMap<>();
	        m.put("productId", rs.getInt("ProductID"));
	        m.put("productName", rs.getString("ProductName"));
	        m.put("image", rs.getString("Image"));
	        m.put("minPrice", rs.getBigDecimal("MinPrice"));
	        m.put("maxPrice", rs.getBigDecimal("MaxPrice"));
	        return m;
	    }, productId);
	}

	// ProductRepository.java
	public List<Product> findByIds(List<Integer> ids) {
		if (ids == null || ids.isEmpty())
			return List.of();

		List<Integer> cleaned = ids.stream().filter(Objects::nonNull).filter(x -> x > 0).distinct().toList();

		if (cleaned.isEmpty())
			return List.of();

		String placeholders = String.join(",", Collections.nCopies(cleaned.size(), "?"));
		String sql = "SELECT * FROM Products WHERE ProductID IN (" + placeholders + ")";

		try {
			return jdbcTemplate.query(sql, rowMapperForProduct, cleaned.toArray());
		} catch (Exception e) {
			System.err.println("findByIds error: " + e.getMessage());
			return List.of();
		}
	}

	public List<Product> findRelatedByCategory(Integer categoryId, Integer shopId, Integer excludeProductId,
			int limit) {
		String sql = """
				    SELECT TOP (?) *
				    FROM Products
				    WHERE Status = 1
				      AND CategoryID = ?
				      AND ShopID = ?
				      AND ProductID <> ?
				    ORDER BY CreatedAt DESC
				""";
		return jdbcTemplate.query(sql, rowMapperForProduct, limit, categoryId, shopId, excludeProductId);
	}

	public List<Product> findRelatedByShopExcludeIds(Integer shopId, Integer excludeProductId, List<Integer> excludeIds,
			int limit) {
		StringBuilder sql = new StringBuilder("""
				    SELECT TOP (?) *
				    FROM Products
				    WHERE Status = 1
				      AND ShopID = ?
				      AND ProductID <> ?
				""");

		List<Object> params = new ArrayList<>();
		params.add(limit);
		params.add(shopId);
		params.add(excludeProductId);

		if (excludeIds != null && !excludeIds.isEmpty()) {
			sql.append(" AND ProductID NOT IN (");
			sql.append(excludeIds.stream().map(x -> "?").collect(java.util.stream.Collectors.joining(",")));
			sql.append(") ");
			params.addAll(excludeIds);
		}

		sql.append(" ORDER BY CreatedAt DESC ");
		return jdbcTemplate.query(sql.toString(), rowMapperForProduct, params.toArray());
	}

}
