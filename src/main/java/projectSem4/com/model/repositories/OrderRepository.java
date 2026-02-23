package projectSem4.com.model.repositories;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.RowMapperResultSetExtractor;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import jakarta.annotation.PostConstruct;
import projectSem4.com.dto.RecentOrderDTO;
import projectSem4.com.model.entities.Address;
import projectSem4.com.model.entities.Addresses;
import projectSem4.com.model.entities.Order;
import projectSem4.com.model.entities.RefundRequest;
import projectSem4.com.model.modelViews.OrderDiscountView;
import projectSem4.com.model.modelViews.OrderItemView;
import projectSem4.com.model.modelViews.OrderView;


@Repository
public class OrderRepository {
	private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
	
	@Autowired
	private JdbcTemplate jdbcTemplate;
	
	@Autowired
	private RefundRequestRepository rRRepo;

	@PostConstruct
	public void logSingletonInstance() {
		System.out.println("✅ Order initialized. hashCode: " + System.identityHashCode(this));
	}

	// RowMapper cho Order
	private RowMapper<Order> rowMapperForOrder = new RowMapper<Order>() {
		@Override
		public Order mapRow(ResultSet rs, int rowNum) throws SQLException {
			Integer BuyerID = rs.getInt("BuyerID");
			Integer ShopID = rs.getInt("ShopID");
			String orderId = rs.getString("OrderID");
			BigDecimal totalAmount = rs.getBigDecimal("TotalAmount");
			Integer FlashSaleStatus = rs.getInt("FlashSaleStatus");
			String PaymentMethod = rs.getString("PaymentMethod");
			Integer status = rs.getInt("Status");
			LocalDateTime orderDate = rs.getTimestamp("OrderDate").toLocalDateTime();
			BigDecimal Refund = rs.getBigDecimal("Refund");
			BigDecimal ShippingFee = rs.getBigDecimal("ShippingFee");
			var addressJson = rs.getString("DeliveryAddressJson");
			Address addressbuyer = null;
			if(addressJson != null) {
				try {
   					addressbuyer  = mapper.readValue(addressJson, Address.class);
   				} catch (Exception e) {
   					addressbuyer = null;
   				}
			}
			String orderNote = rs.getString("OrderNote");
			String cancelReason = rs.getString("CancelReason");
			Timestamp cancelledAt = rs.getTimestamp("CancelledAt");
			Timestamp confirmedAt = rs.getTimestamp("ConfirmedAt") ;
			Timestamp completedAt = rs.getTimestamp("CompletedAt");
   				
   			

			// Map dữ liệu và tạo đối tượng Order
			Order Order = new Order(orderId,BuyerID,ShopID,orderDate,totalAmount,status,
					PaymentMethod,FlashSaleStatus,Refund,ShippingFee, addressbuyer,
					orderNote,cancelReason,cancelledAt == null ? null : cancelledAt.toLocalDateTime(),
							confirmedAt == null ? null : confirmedAt.toLocalDateTime(),
									completedAt == null ? null : completedAt.toLocalDateTime()		
					);
			
			return Order;
		}
	};

	// Tạo một Order mới
	public Map<String, Object> createOrder(Order Order) {
		Map<String, Object> a = new HashMap<>();
		
		try {
            
            var addressJson = mapper.writeValueAsString(Order.getDeliveryAddressJson());
            
			
			String sql = "INSERT INTO Orders (OrderID ,BuyerID ,ShopID , OrderDate, TotalAmount, Status, "
					+ "PaymentMethod ,FlashSaleStatus ,Refund ,ShippingFee, DeliveryAddressJson) "
					+ "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
			int rows = jdbcTemplate.update(sql,
					Order.getOrderId(),
					Order.getBuyerId(), Order.getShopId(),
					Order.getOrderDate(), Order.getTotalAmount(), Order.getStatus(), 
					Order.getPaymentMethod(),Order.getFlashSaleStatus(), Order.getRefund(), Order.getShippingFee(),
					addressJson
					);
			if(rows > 0) {
				a.put("message", "Order registration successful!");
				a.put("rows", rows);
			} else {
				a.put("message", "Order registration failed!");
				a.put("rows", rows);
			}
			
			
		} catch (Exception e) {
			e.printStackTrace();
			a.put("message", "Order registration failed!");
			a.put("rows", 0);
		}
		return a;
	}

	// Xóa Order theo ID
	public String deleteOrder(int OrderId) {
		try {
			String sql = "Update FROM Orders Set Status = ? WHERE OrderID = ?";
			int rows = jdbcTemplate.update(sql, 4, OrderId);
			return rows > 0 ? "Order deleted successfully!" : "Deleting the Order failed!";
		} catch (Exception e) {
			e.printStackTrace();
			return "Error when deleting Order : " + e.getMessage();
		}
	}

	
	
	public List<Order> findAllOrders() {
        try {
            String sql = "SELECT * FROM Orders ORDER BY OrderID DESC";
            return jdbcTemplate.query(sql, rowMapperForOrder);
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy tất cả cửa hàng: " + e.getMessage());
            return List.of();
        }
    }

	// Tìm Order theo trang và số lượng
	public List<Order> findAllPaged(int page, int size) {
		try {
			int offset = (page - 1) * size;
			String sql = "SELECT * FROM Orders ORDER BY OrderID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
			return jdbcTemplate.query(sql, rowMapperForOrder, offset, size);
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

//	 Tìm kiếm Order theo tên
	public Map<String, Object> fillterOrderByShopId(int page, int size, String keyword, Date date, String status, String payment, int shopId) {
	    Map<String, Object> res = new HashMap<>();
	    try {
	        SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
	            .withProcedureName("FilterOrdersByShopId")
	            .declareParameters(
	                new SqlParameter("PageIndex", Types.INTEGER),
	                new SqlParameter("PageSize", Types.INTEGER),
	                new SqlParameter("ShopId", Types.INTEGER),
	                new SqlParameter("Keyword", Types.NVARCHAR),
	                new SqlParameter("PaymentMethod", Types.NVARCHAR),
	                new SqlParameter("Status", Types.NVARCHAR),
	                new SqlParameter("OrderDate", Types.DATE)
	            )
	            .returningResultSet("orders", new BeanPropertyRowMapper<>(OrderView.class))
	            .returningResultSet("meta", (rs, rowNum) -> {
	                Map<String, Object> meta = new HashMap<>();
	                meta.put("TotalRows", rs.getInt("TotalRows"));
	                meta.put("TotalPages", rs.getInt("TotalPages"));
	                return meta;
	            });

	        MapSqlParameterSource params = new MapSqlParameterSource()
	            .addValue("PageIndex", page)
	            .addValue("PageSize", size)
	            .addValue("Keyword", keyword == "" ? null : keyword)
	            .addValue("PaymentMethod", payment == "" ? null : payment)
	            .addValue("Status", status)
	            .addValue("ShopId", shopId)
	            .addValue("OrderDate", date != null ? new java.sql.Date(date.getTime()) : null);

	        Map<String, Object> result = call.execute(params);

	        @SuppressWarnings("unchecked")
	        List<OrderView> orders = (List<OrderView>) result.get("orders");

	        @SuppressWarnings("unchecked")
	        List<Map<String, Object>> metaList = (List<Map<String, Object>>) result.get("meta");

	        Map<String, Object> meta = metaList.isEmpty() ? new HashMap<>() : metaList.get(0);

	        res.put("orders", orders);
	        res.put("totalRows", meta.get("TotalRows"));
	        res.put("totalPages", meta.get("TotalPages"));
	        res.put("page", page);

	    } catch (Exception e) {
	        e.printStackTrace();
	        res = null;
	    }
	    return res;
	}


    // Lấy tên cửa hàng theo OrderId
    public String getOrderNameById(int OrderId) {
        try {
            String sql = "SELECT OrderName FROM Orders WHERE OrderID=?";
            return jdbcTemplate.queryForObject(sql, String.class, OrderId);
        } catch (Exception e) {
            System.err.println("Error when retrieving store name ID=" + OrderId + ": " + e.getMessage());
            return null;
        }
    }
    
    public int updateStatusInven(int status, String orderId, String reson) {
    	try {
    		SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
			        .withProcedureName("UpdateOrderAndInventory")
			        .declareParameters(
			                new SqlParameter("OrderID", Types.NVARCHAR),
			                new SqlParameter("Action", Types.INTEGER),
			                new SqlParameter("CancelReson", Types.NVARCHAR),
			                new SqlOutParameter("ResultCode", Types.INTEGER)
			            );
			        

			    MapSqlParameterSource params = new MapSqlParameterSource()
			    		.addValue("OrderID", orderId)
			    		.addValue("CancelReson", reson)
			    		.addValue("Action", status);
			    Map<String, Object> result = call.execute(params);
			    
			    var a = (Integer) result.get("ResultCode");
			    if(a == null) {
			    	a = 0;
			    }
			    return a;
		} catch (Exception e) {
			 System.err.println("Failed to execute UpdateOrderAndInventory");
			    System.err.println("OrderID=" + orderId + ", Action=" + status);
			    e.printStackTrace();
			return 0;
		}
    }
    
    public int updateStatusPaymentSuccess(String transactionCode, int Status) {
    	try {
    		SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
			        .withProcedureName("SetOrderStatusByPaymentID")
			        .declareParameters(
			                new SqlParameter("TransactionCode", Types.NVARCHAR),
			                new SqlParameter("Action", Types.INTEGER),
			                new SqlOutParameter("Result", Types.INTEGER)
			            );
			        

			    MapSqlParameterSource params = new MapSqlParameterSource()
			    		.addValue("TransactionCode", transactionCode)
			    		.addValue("Action", Status);
			    Map<String, Object> result = call.execute(params);
			    
			    var a = (Integer) result.get("Result");
			    if(a == null) {
			    	a = 0;
			    }
			    return a;
		} catch (Exception e) {
			 System.err.println("Failed to execute SetPendingAndReserveByPaymentID");
			    System.err.println("transactionCode = " + transactionCode);
			    e.printStackTrace();
			return 0;
		}
    }
    
    public Order getOrderByShop(String orderId ,int shopId) {
    	try {
            String sql = "SELECT * FROM Orders WHERE OrderID=? And ShopID = ?";
            var result = jdbcTemplate.query(sql, rowMapperForOrder, orderId, shopId);
            return result.isEmpty() ? null : result.get(0);
        } catch (Exception e) {
            System.err.println("Error when select order " + orderId + ": " + e.getMessage());
            return null;
        }
    	
    }
    
    public OrderView getOrderViewByOrderId(String orderId) {
        String sql = "SELECT " +
                "o.OrderID AS orderId, " +
                "o.BuyerID AS buyerId, " +
                "u.FullName AS buyerName, " +
                "o.ShopID AS shopId, " +
                "s.ShopName AS shopName, " +
                "o.OrderDate AS orderDate, " +
                "o.TotalAmount AS totalAmount, " +
                "o.Status AS status, " +
                "o.PaymentMethod AS paymentMethod, " +
                "sh.ShipmentID AS shipmentId, " +
                "sh.Status AS shipmentStatus, " +
                "o.FlashSaleStatus AS flashSaleStatus, " +
                "o.Refund AS refund, " +
                "o.ShippingFee AS shippingFee, " +
                "o.OrderNote AS orderNote, " +
                "o.CancelReason AS cancelReason, " +
                "o.CancelledAt AS cancelledAt, " +
                "o.ConfirmedAt AS confirmedAt, " +
                "o.CompletedAt AS completedAt, " +
                "o.DeliveryAddressJson AS deliveryAddressJson, " +

                "i.OrderItemID AS orderItemId, " +
                "i.OrderID AS itemOrderId, " +
                "i.ProductVariantID AS productVariantId, " +
                "pv.VariantName AS productVariantName, " +
                "i.Quantity AS quantity, " +
                "i.UnitPrice AS unitPrice, " +
                "i.FlashSaleID AS itemFlashSaleId, " +
                "f.Name AS itemFlashSaleName, " +
                "i.Subtotal AS subtotal, " +
                "pv.Image AS productVariantImage, " +

                "od.OrderDiscountID AS orderDiscountId, " +
                "od.CouponID, " +
                "od.DiscountType, " +
                "od.DiscountValue, " +
                "od.Description, " +
                "od.CreatedAt, " +
                "c.Code, " +
                "c.CouponType, " +
                "i.DiscountAllocated, " +
                "i.FinalPrice, " +
                "i.UnitFinalPrice " +

                "FROM Orders o " +
                "LEFT JOIN OrderItems i ON o.OrderID = i.OrderID " +
                "LEFT JOIN Users u ON o.BuyerID = u.UserID " +
                "LEFT JOIN Shops s ON o.ShopID = s.ShopID " +
                "LEFT JOIN FlashSales f ON i.FlashSaleID = f.FlashSaleID " +
                "LEFT JOIN ProductVariants pv ON i.ProductVariantID = pv.VariantID " +
                "LEFT JOIN OrderDiscounts od ON od.OrderID = o.OrderID " +
                "LEFT JOIN Coupons c ON c.CouponID = od.CouponID " +
                "LEFT JOIN Shipments sh ON sh.OrderID = o.OrderID " +
                "WHERE o.OrderID = ?";

        try {
            return jdbcTemplate.query(sql, rs -> {
                OrderView order = null;
                Map<Integer, OrderItemView> itemMap = new LinkedHashMap<>();
                Map<Integer, OrderDiscountView> discountMap = new LinkedHashMap<>();

                while (rs.next()) {
                    if (order == null) {
                        order = new OrderView();
                        order.setOrderId(rs.getString("orderId"));
                        order.setBuyerId(rs.getInt("buyerId"));
                        order.setBuyerName(rs.getString("buyerName"));
                        order.setShopId(rs.getInt("shopId"));
                        order.setShopName(rs.getString("shopName"));
                        order.setOrderDate(rs.getTimestamp("orderDate") != null
                                ? rs.getTimestamp("orderDate").toLocalDateTime()
                                : null);
                        order.setTotalAmount(rs.getBigDecimal("totalAmount"));
                        order.setStatus(rs.getInt("status"));
                        order.setPaymentMethod(rs.getString("paymentMethod"));
                        order.setShipmentId(rs.getString("shipmentId"));
                        order.setFlashSaleStatus(rs.getInt("flashSaleStatus"));
                        order.setRefund(rs.getBigDecimal("refund"));
                        order.setShippingFee(rs.getBigDecimal("shippingFee"));
                        order.setShipmentStatus(rs.getInt("shipmentStatus"));
                        order.setCancelReason(rs.getString("cancelReason"));
                        order.setOrderNote(rs.getString("orderNote"));
                        order.setConfirmedAt(rs.getTimestamp("confirmedAt") != null
                                ? rs.getTimestamp("confirmedAt").toLocalDateTime()
                                : null);
                        order.setCancelledAt(rs.getTimestamp("cancelledAt") != null
                                ? rs.getTimestamp("cancelledAt").toLocalDateTime()
                                : null);
                        order.setCompletedAt(rs.getTimestamp("completedAt") != null
                                ? rs.getTimestamp("completedAt").toLocalDateTime()
                                : null);
                        var addressJson = rs.getString("deliveryAddressJson");
            			Address addressbuyer = null;
            			if(addressJson != null) {
            				try {
               					addressbuyer  = mapper.readValue(addressJson, Address.class);
               				} catch (Exception e) {
               					addressbuyer = null;
               				}
            			}
            			if(addressbuyer != null) {
            				order.setDeliveryAddressJson(addressbuyer);
            			}
                        
                    }

                    // ✅ Xử lý items (tránh duplicate)
                    int itemId = rs.getInt("orderItemId");
                    if (itemId > 0 && !itemMap.containsKey(itemId)) {
                        OrderItemView item = new OrderItemView();
                        item.setOrderItemId(itemId);
                        item.setOrderId(rs.getString("itemOrderId"));
                        item.setProductVariantId(rs.getInt("productVariantId"));
                        item.setProductVariantName(rs.getString("productVariantName"));
                        item.setQuantity(rs.getInt("quantity"));
                        item.setUnitPrice(rs.getBigDecimal("unitPrice"));
                        item.setFlashSaleId(rs.getInt("itemFlashSaleId"));
                        item.setFlashSaleName(rs.getString("itemFlashSaleName"));
                        item.setSubtotal(rs.getBigDecimal("subtotal"));
                        item.setProductVariantImage(rs.getString("productVariantImage"));
                        item.setDiscountAllocated(rs.getBigDecimal("discountAllocated"));
                        item.setFinalPrice(rs.getBigDecimal("finalPrice"));
                        item.setUnitFinalPrice(rs.getBigDecimal("unitFinalPrice"));

                        itemMap.put(itemId, item);
                    }

                    // ✅ Xử lý discounts (tránh duplicate)
                    Integer discountId = rs.getObject("orderDiscountId", Integer.class);
                    if (discountId != null && !discountMap.containsKey(discountId)) {
                        OrderDiscountView od = new OrderDiscountView();
                        od.setOrderDiscountId(discountId);
                        od.setCouponId(rs.getInt("CouponID"));
                        od.setDiscountType(rs.getString("DiscountType"));
                        od.setDiscountValue(rs.getBigDecimal("DiscountValue"));
                        od.setDescription(rs.getString("Description"));
                        od.setCreatedAt(rs.getTimestamp("CreatedAt") != null
                                ? rs.getTimestamp("CreatedAt").toLocalDateTime()
                                : null);
                        od.setCouponCode(rs.getString("Code"));
                        od.setCouponType(rs.getString("CouponType"));

                        discountMap.put(discountId, od);
                    }
                }

                if (order != null) {
                    order.setItems(new ArrayList<>(itemMap.values()));
                    order.setDiscounts(new ArrayList<>(discountMap.values()));
                }

                return order;
            }, orderId);
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy order " + orderId + ": " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    public Map<String, Object> getOrderViewByUserId(int userId, Integer status, int pageIndex, int pageSize) {
        try {
            SimpleJdbcCall jdbcCall = new SimpleJdbcCall(jdbcTemplate)
                    .withProcedureName("GetOrdersWithItemsPagedByBuyerId")
                    .declareParameters(
                            new SqlParameter("BuyerId", Types.INTEGER),
                            new SqlParameter("Status", Types.INTEGER),
                            new SqlParameter("PageIndex", Types.INTEGER),
                            new SqlParameter("PageSize", Types.INTEGER),
                            new SqlOutParameter("TotalPages", Types.INTEGER),
                            new SqlOutParameter("TotalRows", Types.INTEGER)
                    );

            MapSqlParameterSource params = new MapSqlParameterSource()
                    .addValue("BuyerId", userId)
                    .addValue("Status", status)
                    .addValue("PageIndex", pageIndex)
                    .addValue("PageSize", pageSize);

            Map<String, Object> out = jdbcCall.execute(params);

            List<Map<String, Object>> rows = (List<Map<String, Object>>) out.get("#result-set-1");
            Map<String, OrderView> orderMap = new LinkedHashMap<>();

            for (Map<String, Object> row : rows) {
                String orderId = String.valueOf(row.get("orderId")); // alias đã là orderId
                OrderView order = orderMap.get(orderId);

                if (order == null) {
                    order = new OrderView();
                    order.setOrderId(orderId);
                    order.setBuyerId((Integer) row.get("buyerId"));
                    order.setBuyerName((String) row.get("buyerName"));
                    order.setShopId((Integer) row.get("shopId"));
                    order.setShopName((String) row.get("shopName"));
                    order.setStatus((Integer) row.get("status"));
                    order.setPaymentMethod((String) row.get("paymentMethod"));
                    order.setOrderDate(row.get("orderDate") != null
                            ? ((Timestamp) row.get("orderDate")).toLocalDateTime()
                            : null);
                    order.setTotalAmount(
                    	    row.get("totalAmount") != null
                    	        ? new BigDecimal(row.get("totalAmount").toString())
                    	        : BigDecimal.ZERO
                    	);
                    order.setRefund(
                    	    row.get("refund") != null
                    	        ? new BigDecimal(row.get("refund").toString())
                    	        : BigDecimal.ZERO
                    	);
                    order.setShippingFee(
                    		row.get("shippingFee") != null
                    		? new BigDecimal(row.get("shippingFee").toString())
                    				: BigDecimal.ZERO
                    		);
                    var shipmentId =  row.get("shipmentId");
                    if(shipmentId != null) {
                    	order.setShipmentId((String) shipmentId);
                    }
                    var shipmentStatus = row.get("shipmentStatus");
                    if(shipmentStatus != null) {
                    	order.setShipmentStatus((Integer) shipmentStatus);
                    }
                    var rR = rRRepo.findByOrder(orderId);
                    if(rR == null) {
                    	order.setCanRequestRefund(true);
                    }
                    
                   

                 // ✅ lấy danh sách discount cho order
                    String sqlDiscount =
                            "SELECT od.OrderDiscountID, od.CouponID, od.DiscountType, od.DiscountValue, " +
                            "od.Description, od.CreatedAt, c.Code, c.CouponType " +   // thêm khoảng trắng sau CouponType
                            "FROM OrderDiscounts od " +
                            "JOIN Coupons c ON c.CouponID = od.CouponID " +
                            "WHERE od.OrderID = ?";

                    List<OrderDiscountView> discounts = jdbcTemplate.query(
                            sqlDiscount,
                            (rs, rowNum) -> {
                                OrderDiscountView od = new OrderDiscountView();
                                od.setOrderDiscountId(rs.getInt("OrderDiscountID"));
                                od.setCouponId(rs.getInt("CouponID"));
                                od.setDiscountType(rs.getString("DiscountType"));
                                od.setDiscountValue(rs.getBigDecimal("DiscountValue"));
                                od.setDescription(rs.getString("Description"));
                                od.setCreatedAt(
                                    rs.getTimestamp("CreatedAt") != null
                                        ? rs.getTimestamp("CreatedAt").toLocalDateTime()
                                        : null
                                );
                                od.setCouponCode(rs.getString("Code"));
                                od.setCouponType(rs.getString("CouponType"));
                                return od;
                            },
                            orderId // truyền thẳng vào đây
                    );

                    order.setDiscounts(discounts);
                    orderMap.put(orderId, order);
                }

                // ✅ thêm item
                OrderItemView item = new OrderItemView();
                item.setOrderItemId((Integer) row.get("orderItemId"));
                item.setOrderId(orderId);
                item.setProductVariantId((Integer) row.get("productVariantId"));
                item.setProductVariantName((String) row.get("productVariantName"));
                item.setQuantity((Integer) row.get("quantity"));
                item.setUnitPrice(
                		row.get("unitPrice") != null
                		? new BigDecimal(row.get("unitPrice").toString())
                				: BigDecimal.ZERO
                		);
                item.setSubtotal(
                		row.get("subtotal") != null
                		? new BigDecimal(row.get("subtotal").toString())
                				: BigDecimal.ZERO
                		);
                item.setDiscountAllocated(
                		row.get("discountAllocated") != null
                		? new BigDecimal(row.get("discountAllocated").toString())
                				: BigDecimal.ZERO
                		);
                item.setFinalPrice(
                		row.get("finalPrice") != null
                		? new BigDecimal(row.get("finalPrice").toString())
                				: BigDecimal.ZERO
                		);
                item.setUnitFinalPrice(
                		row.get("unitFinalPrice") != null
                		? new BigDecimal(row.get("unitFinalPrice").toString())
                				: BigDecimal.ZERO
                		);
                item.setFlashSaleId(row.get("flashSaleId") != null ? (Integer) row.get("flashSaleId") : 0);
                item.setFlashSaleName((String) row.get("flashSaleName"));
                item.setProductVariantImage((String) row.get("productVariantImage"));
                order.getItems().add(item);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("orders", new ArrayList<>(orderMap.values()));
            result.put("totalPages", out.get("TotalPages"));
            result.put("totalRows", out.get("TotalRows"));
            return result;

        } catch (Exception e) {
            System.err.println("Lỗi khi lấy order by : " + userId + ": " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    public Order getOrderById(String orderId) {
        try {
            String sql = "SELECT * FROM Orders WHERE OrderID = ?";
            var result = jdbcTemplate.query(sql, rowMapperForOrder, orderId);
            
            
            return result.isEmpty() ? null : result.get(0);
            		
        } catch (Exception e) {
            e.printStackTrace(); // log lỗi để dễ debug
            return null;
        }
    }
    
    public int autoCancelUnpaidOrders() {
    	try {
    		 SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
    	                .withProcedureName("AutoCancelUnpaidOrders");

    	        Map<String, Object> out = call.execute();

    	        List<Map<String, Object>> result = (List<Map<String, Object>>) out.get("#result-set-1");

    	        if (result != null && !result.isEmpty()) {
    	            Number cancelledOrders = (Number) result.get(0).get("CancelledOrders");
    	            return cancelledOrders.intValue();
    	        }

    	        
		} catch (Exception e) {
			e.printStackTrace();
		}
       return 0;
    }
    
    public OrderView getOrderViewByShipmentId(String shipmentId) {
        String sql = "SELECT " +
                "o.OrderID AS orderId, " +
                "o.BuyerID AS buyerId, " +
                "u.FullName AS buyerName, " +
                "o.ShopID AS shopId, " +
                "s.ShopName AS shopName, " +
                "o.OrderDate AS orderDate, " +
                "o.TotalAmount AS totalAmount, " +
                "o.Status AS status, " +
                "o.PaymentMethod AS paymentMethod, " +
                "sh.ShipmentID AS shipmentId, " +
                "sh.Status AS shipmentStatus, " +
                "o.FlashSaleStatus AS flashSaleStatus, " +
                "o.Refund AS refund, " +
                "o.ShippingFee AS shippingFee, " +
                "o.OrderNote AS orderNote, " +
                "o.CancelReason AS cancelReason, " +
                "o.CancelledAt AS cancelledAt, " +
                "o.ConfirmedAt AS confirmedAt, " +
                "o.CompletedAt AS completedAt, " +

                "i.OrderItemID AS orderItemId, " +
                "i.OrderID AS itemOrderId, " +
                "i.ProductVariantID AS productVariantId, " +
                "pv.VariantName AS productVariantName, " +
                "i.Quantity AS quantity, " +
                "i.UnitPrice AS unitPrice, " +
                "i.FlashSaleID AS itemFlashSaleId, " +
                "f.Name AS itemFlashSaleName, " +
                "i.Subtotal AS subtotal, " +
                "pv.Image AS productVariantImage, " +

                "od.OrderDiscountID AS orderDiscountId, " +
                "od.CouponID, " +
                "od.DiscountType, " +
                "od.DiscountValue, " +
                "od.Description, " +
                "od.CreatedAt, " +
                "c.Code, " +
                "c.CouponType, " +
                "i.DiscountAllocated, " +
                "i.FinalPrice, " +
                "i.UnitFinalPrice " +

                "FROM Orders o " +
                "LEFT JOIN OrderItems i ON o.OrderID = i.OrderID " +
                "LEFT JOIN Users u ON o.BuyerID = u.UserID " +
                "LEFT JOIN Shops s ON o.ShopID = s.ShopID " +
                "LEFT JOIN FlashSales f ON i.FlashSaleID = f.FlashSaleID " +
                "LEFT JOIN ProductVariants pv ON i.ProductVariantID = pv.VariantID " +
                "LEFT JOIN OrderDiscounts od ON od.OrderID = o.OrderID " +
                "LEFT JOIN Coupons c ON c.CouponID = od.CouponID " +
                "LEFT JOIN Shipments sh ON sh.OrderID = o.OrderID " +
                "WHERE sh.ShipmentID = ?";

        try {
            return jdbcTemplate.query(sql, rs -> {
                OrderView order = null;
                Map<Integer, OrderItemView> itemMap = new LinkedHashMap<>();
                Map<Integer, OrderDiscountView> discountMap = new LinkedHashMap<>();

                while (rs.next()) {
                    if (order == null) {
                        order = new OrderView();
                        order.setOrderId(rs.getString("orderId"));
                        order.setBuyerId(rs.getInt("buyerId"));
                        order.setBuyerName(rs.getString("buyerName"));
                        order.setShopId(rs.getInt("shopId"));
                        order.setShopName(rs.getString("shopName"));
                        order.setOrderDate(rs.getTimestamp("orderDate") != null
                                ? rs.getTimestamp("orderDate").toLocalDateTime()
                                : null);
                        order.setTotalAmount(rs.getBigDecimal("totalAmount"));
                        order.setStatus(rs.getInt("status"));
                        order.setPaymentMethod(rs.getString("paymentMethod"));
                        order.setShipmentId(rs.getString("shipmentId"));
                        order.setFlashSaleStatus(rs.getInt("flashSaleStatus"));
                        order.setRefund(rs.getBigDecimal("refund"));
                        order.setShippingFee(rs.getBigDecimal("shippingFee"));
                        order.setCancelReason(rs.getString("cancelReason"));
                        order.setOrderNote(rs.getString("orderNote"));
                        order.setConfirmedAt(rs.getTimestamp("confirmedAt") != null
                                ? rs.getTimestamp("confirmedAt").toLocalDateTime()
                                : null);
                        order.setCancelledAt(rs.getTimestamp("cancelledAt") != null
                                ? rs.getTimestamp("cancelledAt").toLocalDateTime()
                                : null);
                        order.setCompletedAt(rs.getTimestamp("completedAt") != null
                                ? rs.getTimestamp("completedAt").toLocalDateTime()
                                : null);
                    }

                    // ✅ Xử lý items (tránh duplicate)
                    int itemId = rs.getInt("orderItemId");
                    if (itemId > 0 && !itemMap.containsKey(itemId)) {
                        OrderItemView item = new OrderItemView();
                        item.setOrderItemId(itemId);
                        item.setOrderId(rs.getString("itemOrderId"));
                        item.setProductVariantId(rs.getInt("productVariantId"));
                        item.setProductVariantName(rs.getString("productVariantName"));
                        item.setQuantity(rs.getInt("quantity"));
                        item.setUnitPrice(rs.getBigDecimal("unitPrice"));
                        item.setFlashSaleId(rs.getInt("itemFlashSaleId"));
                        item.setFlashSaleName(rs.getString("itemFlashSaleName"));
                        item.setSubtotal(rs.getBigDecimal("subtotal"));
                        item.setProductVariantImage(rs.getString("productVariantImage"));
                        item.setDiscountAllocated(rs.getBigDecimal("discountAllocated"));
                        item.setFinalPrice(rs.getBigDecimal("finalPrice"));
                        item.setUnitFinalPrice(rs.getBigDecimal("unitFinalPrice"));

                        itemMap.put(itemId, item);
                    }

                    // ✅ Xử lý discounts (tránh duplicate)
                    Integer discountId = rs.getObject("orderDiscountId", Integer.class);
                    if (discountId != null && !discountMap.containsKey(discountId)) {
                        OrderDiscountView od = new OrderDiscountView();
                        od.setOrderDiscountId(discountId);
                        od.setCouponId(rs.getInt("CouponID"));
                        od.setDiscountType(rs.getString("DiscountType"));
                        od.setDiscountValue(rs.getBigDecimal("DiscountValue"));
                        od.setDescription(rs.getString("Description"));
                        od.setCreatedAt(rs.getTimestamp("CreatedAt") != null
                                ? rs.getTimestamp("CreatedAt").toLocalDateTime()
                                : null);
                        od.setCouponCode(rs.getString("Code"));
                        od.setCouponType(rs.getString("CouponType"));

                        discountMap.put(discountId, od);
                    }
                }

                if (order != null) {
                    order.setItems(new ArrayList<>(itemMap.values()));
                    order.setDiscounts(new ArrayList<>(discountMap.values()));
                }

                return order;
            }, shipmentId);
        } catch (Exception e) {
            System.err.println("Lỗi khi lấy order " + shipmentId + ": " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    public int totalOrderByShop(int shopId) {
        try {
            String sql = """
                SELECT COUNT(*) 
                FROM Orders
                WHERE ShopID = ?
                  AND Status IN ('5', '6', '8')
            """;

            var count  = jdbcTemplate.queryForObject(sql, Integer.class, shopId);
            return count != null ? count : 0;

        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }
    
 // Tổng doanh thu
    public Double getTotalRevenue() {
        String sql = "SELECT ISNULL(SUM(TotalAmount), 0) FROM Orders WHERE Status = 5";
        return jdbcTemplate.queryForObject(sql, Double.class);
    }
    
    // Tổng doanh thu theo khoảng thời gian
    public Double getTotalRevenueByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        String sql = "SELECT ISNULL(SUM(TotalAmount), 0) FROM Orders " +
                     "WHERE Status = 4 AND OrderDate BETWEEN ? AND ?";
        return jdbcTemplate.queryForObject(sql, Double.class, startDate, endDate);
    }
    
    // Đếm tổng số đơn hàng
    public Long countAllOrders() {
        String sql = "SELECT COUNT(*) FROM Orders";
        return jdbcTemplate.queryForObject(sql, Long.class);
    }
    
    // Đếm đơn hàng chờ xử lý
    public Long countPendingOrders() {
        String sql = "SELECT COUNT(*) FROM Orders WHERE Status = 1";
        return jdbcTemplate.queryForObject(sql, Long.class);
    }
    
    // Đếm đơn hàng theo trạng thái
    public Long countByStatus(Integer status) {
        String sql = "SELECT COUNT(*) FROM Orders WHERE Status = ?";
        return jdbcTemplate.queryForObject(sql, Long.class, status);
    }
    
    // Lấy đơn hàng gần đây
    public List<RecentOrderDTO> findRecentOrders(int limit) {
        String sql = "SELECT TOP(?) o.OrderID, u.FullName as BuyerName, s.ShopName, " +
                     "o.TotalAmount, o.Status, o.OrderDate " +
                     "FROM Orders o " +
                     "INNER JOIN Users u ON o.BuyerID = u.UserID " +
                     "INNER JOIN Shops s ON o.ShopID = s.ShopID " +
                     "ORDER BY o.OrderDate DESC";
        
        return jdbcTemplate.query(sql, new RecentOrderRowMapper(), limit);
    }
    
    // Doanh thu theo ngày trong tuần
    public List<Object[]> getRevenueByDayOfWeek() {
        String sql = "SELECT DATEPART(WEEKDAY, OrderDate) as dayOfWeek, SUM(TotalAmount) as revenue " +
                     "FROM Orders " +
                     "WHERE Status = 4 AND OrderDate >= DATEADD(day, -7, GETDATE()) " +
                     "GROUP BY DATEPART(WEEKDAY, OrderDate) " +
                     "ORDER BY dayOfWeek";
        
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Object[]{
            rs.getInt("dayOfWeek"),
            rs.getDouble("revenue")
        });
    }
    
    // Doanh thu theo tháng
    public List<Object[]> getRevenueByMonth() {
        String sql = "SELECT MONTH(OrderDate) as month, SUM(TotalAmount) as revenue " +
                     "FROM Orders " +
                     "WHERE Status = 4 AND YEAR(OrderDate) = YEAR(GETDATE()) " +
                     "GROUP BY MONTH(OrderDate) " +
                     "ORDER BY month";
        
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Object[]{
            rs.getInt("month"),
            rs.getDouble("revenue")
        });
    }
    
    private static class RecentOrderRowMapper implements RowMapper<RecentOrderDTO> {
        @Override
        public RecentOrderDTO mapRow(ResultSet rs, int rowNum) throws SQLException {
            RecentOrderDTO dto = new RecentOrderDTO();
            dto.setOrderId(rs.getString("OrderID"));
            dto.setBuyerName(rs.getString("BuyerName"));
            dto.setShopName(rs.getString("ShopName"));
            dto.setTotalAmount(rs.getDouble("TotalAmount"));
            dto.setStatus(rs.getInt("Status"));
            dto.setOrderDate(rs.getTimestamp("OrderDate").toLocalDateTime());
            return dto;
        }
    }
    
    /**
     * Đếm số đơn hàng của shop trong khoảng thời gian
     */
    public int countByShopIdAndDateRange(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        String sql = "SELECT COUNT(*) FROM Orders WHERE ShopID = ? AND OrderDate BETWEEN ? AND ?";
        try {
            Integer count = jdbcTemplate.queryForObject(sql, Integer.class, shopId, startDate, endDate);
            return count != null ? count : 0;
        } catch (DataAccessException e) {
//            logger.error("Error counting orders for shopId: {}", shopId, e);
            return 0;
        }
    }
    
    /**
     * Đếm số đơn hàng theo trạng thái
     */
    public int countByShopIdAndStatus(int shopId, int status) {
        final String sql =
                "SELECT COUNT(*) FROM Orders WHERE ShopID = ? AND Status = ?";

        try {
            return jdbcTemplate.queryForObject(sql, Integer.class, shopId, status);
        } catch (DataAccessException ex) {
        	ex.printStackTrace();
            return 0;
        }
    }
    
    /**
     * Lấy danh sách đơn hàng gần đây
     */
    public List<OrderView> findRecentOrdersByShop(Integer shopId, int limit) {
    	String sql = """
    			SELECT
    			    o.OrderID AS orderId,
    			    o.BuyerID AS buyerId,
    			    u.FullName AS buyerName,
    			    o.ShopID AS shopId,
    			    s.ShopName AS shopName,
    			    o.OrderDate AS orderDate,
    			    o.TotalAmount AS totalAmount,
    			    o.Status AS status,
    			    o.PaymentMethod AS paymentMethod,
    			    sh.ShipmentID AS shipmentId,
    			    sh.Status AS shipmentStatus,
    			    o.FlashSaleStatus AS flashSaleStatus,
    			    o.Refund AS refund,
    			    o.ShippingFee AS shippingFee,
    			    o.OrderNote AS orderNote,
    			    o.CancelReason AS cancelReason,
    			    o.CancelledAt AS cancelledAt,
    			    o.ConfirmedAt AS confirmedAt,
    			    o.CompletedAt AS completedAt,
    			    o.DeliveryAddressJson AS deliveryAddressJson,

    			    i.OrderItemID AS orderItemId,
    			    i.ProductVariantID AS productVariantId,
    			    pv.VariantName AS productVariantName,
    			    i.Quantity AS quantity,
    			    i.UnitPrice AS unitPrice,
    			    i.FlashSaleID AS itemFlashSaleId,
    			    f.Name AS itemFlashSaleName,
    			    i.Subtotal AS subtotal,
    			    pv.Image AS productVariantImage,
    			    i.DiscountAllocated,
    			    i.FinalPrice,
    			    i.UnitFinalPrice,

    			    od.OrderDiscountID AS orderDiscountId,
    			    od.CouponID,
    			    od.DiscountType,
    			    od.DiscountValue,
    			    od.Description,
    			    od.CreatedAt,
    			    c.Code,
    			    c.CouponType
    			FROM Orders o
    			LEFT JOIN OrderItems i ON o.OrderID = i.OrderID
    			LEFT JOIN Users u ON o.BuyerID = u.UserID
    			LEFT JOIN Shops s ON o.ShopID = s.ShopID
    			LEFT JOIN FlashSales f ON i.FlashSaleID = f.FlashSaleID
    			LEFT JOIN ProductVariants pv ON i.ProductVariantID = pv.VariantID
    			LEFT JOIN OrderDiscounts od ON od.OrderID = o.OrderID
    			LEFT JOIN Coupons c ON c.CouponID = od.CouponID
    			LEFT JOIN Shipments sh ON sh.OrderID = o.OrderID
    			WHERE o.ShopID = ?
    			ORDER BY o.OrderDate DESC
    			OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY
    			""";
    	 try {
    	        return jdbcTemplate.query(sql, rs -> {

    	            Map<String, OrderView> orderMap = new LinkedHashMap<>();

    	            while (rs.next()) {
    	                String orderId = rs.getString("orderId");

    	                OrderView order = orderMap.get(orderId);
    	                if (order == null) {
    	                    order = new OrderView();
    	                    order.setOrderId(orderId);
    	                    order.setBuyerId(rs.getInt("buyerId"));
    	                    order.setBuyerName(rs.getString("buyerName"));
    	                    order.setShopId(rs.getInt("shopId"));
    	                    order.setShopName(rs.getString("shopName"));
    	                    order.setOrderDate(rs.getTimestamp("orderDate") != null
    	                            ? rs.getTimestamp("orderDate").toLocalDateTime()
    	                            : null);
    	                    order.setTotalAmount(rs.getBigDecimal("totalAmount"));
    	                    order.setStatus(rs.getInt("status"));
    	                    order.setPaymentMethod(rs.getString("paymentMethod"));
    	                    order.setShipmentId(rs.getString("shipmentId"));
    	                    order.setShipmentStatus(rs.getInt("shipmentStatus"));
    	                    order.setFlashSaleStatus(rs.getInt("flashSaleStatus"));
    	                    order.setRefund(rs.getBigDecimal("refund"));
    	                    order.setShippingFee(rs.getBigDecimal("shippingFee"));
    	                    order.setOrderNote(rs.getString("orderNote"));
    	                    order.setCancelReason(rs.getString("cancelReason"));
    	                    order.setConfirmedAt(toLDT(rs, "confirmedAt"));
    	                    order.setCancelledAt(toLDT(rs, "cancelledAt"));
    	                    order.setCompletedAt(toLDT(rs, "completedAt"));

    	                    // parse address JSON
    	                    String addressJson = rs.getString("deliveryAddressJson");
    	                    if (addressJson != null) {
    	                        try {
    	                            order.setDeliveryAddressJson(
    	                                    mapper.readValue(addressJson, Address.class)
    	                            );
    	                        } catch (Exception ignored) {}
    	                    }

    	                    order.setItems(new ArrayList<>());
    	                    order.setDiscounts(new ArrayList<>());

    	                    orderMap.put(orderId, order);
    	                }

    	                // ==== ITEMS ====
    	                int itemId = rs.getInt("orderItemId");
    	                if (itemId > 0 && order.getItems().stream()
    	                        .noneMatch(i -> i.getOrderItemId() == itemId)) {

    	                    OrderItemView item = new OrderItemView();
    	                    item.setOrderItemId(itemId);
    	                    item.setProductVariantId(rs.getInt("productVariantId"));
    	                    item.setProductVariantName(rs.getString("productVariantName"));
    	                    item.setQuantity(rs.getInt("quantity"));
    	                    item.setUnitPrice(rs.getBigDecimal("unitPrice"));
    	                    item.setFlashSaleId(rs.getInt("itemFlashSaleId"));
    	                    item.setFlashSaleName(rs.getString("itemFlashSaleName"));
    	                    item.setSubtotal(rs.getBigDecimal("subtotal"));
    	                    item.setProductVariantImage(rs.getString("productVariantImage"));
    	                    item.setDiscountAllocated(rs.getBigDecimal("DiscountAllocated"));
    	                    item.setFinalPrice(rs.getBigDecimal("FinalPrice"));
    	                    item.setUnitFinalPrice(rs.getBigDecimal("UnitFinalPrice"));

    	                    order.getItems().add(item);
    	                }

    	                // ==== DISCOUNTS ====
    	                Integer discountId = rs.getObject("orderDiscountId", Integer.class);
    	                if (discountId != null && order.getDiscounts().stream()
    	                        .noneMatch(d -> d.getOrderDiscountId() == discountId)) {

    	                    OrderDiscountView od = new OrderDiscountView();
    	                    od.setOrderDiscountId(discountId);
    	                    od.setCouponId(rs.getInt("CouponID"));
    	                    od.setDiscountType(rs.getString("DiscountType"));
    	                    od.setDiscountValue(rs.getBigDecimal("DiscountValue"));
    	                    od.setDescription(rs.getString("Description"));
    	                    od.setCreatedAt(toLDT(rs, "CreatedAt"));
    	                    od.setCouponCode(rs.getString("Code"));
    	                    od.setCouponType(rs.getString("CouponType"));

    	                    order.getDiscounts().add(od);
    	                }
    	            }

    	            return new ArrayList<>(orderMap.values());
    	        }, shopId, limit);

    	    } catch (DataAccessException e) {
    	        return Collections.emptyList();
    	    }
    }
    
    /**
     * Đếm số khách hàng unique
     */
    public int countDistinctBuyersByShopAndDateRange(Integer shopId, LocalDateTime startDate, LocalDateTime endDate) {
        String sql = "SELECT COUNT(DISTINCT BuyerID) FROM Orders " +
                     "WHERE ShopID = ? AND OrderDate BETWEEN ? AND ?";
        try {
            Integer count = jdbcTemplate.queryForObject(sql, Integer.class, shopId, startDate, endDate);
            return count != null ? count : 0;
        } catch (DataAccessException e) {
//            logger.error("Error counting distinct buyers for shopId: {}", shopId, e);
            return 0;
        }
    }
    
    private LocalDateTime toLDT(ResultSet rs, String col) throws SQLException {
        Timestamp ts = rs.getTimestamp(col);
        return ts != null ? ts.toLocalDateTime() : null;
    }
    
    public List<Order> getOrderByTransactionCode(String transactionCode) {
    	try {
			String sql = """
						select * from Orders o 
						left join PaymentOrders po on po.OrderID = o.OrderID
						Left join Payments p on p.PaymentID = po.PaymentID
						WHERE p.TransactionCode = ? 
					""";
			var result = jdbcTemplate.query(sql, rowMapperForOrder ,transactionCode);
			
			return result;
			
		} catch (Exception e) {
			// TODO: handle exception
			e.printStackTrace();
			return null;
		}
    };
}
