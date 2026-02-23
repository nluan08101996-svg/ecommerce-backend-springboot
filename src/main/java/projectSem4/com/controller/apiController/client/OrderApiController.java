package projectSem4.com.controller.apiController.client;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.model.enums.OrderStatus;
import projectSem4.com.model.modelViews.OrderView;
import projectSem4.com.service.client.CheckoutService;
import projectSem4.com.service.client.OrderService;
import projectSem4.com.service.seller.ShipmentService;
import projectSem4.com.service.shipper.ShipperService;

@RestController
@RequestMapping("api/orders")
public class OrderApiController {
	
    @Autowired
    private CheckoutService checkService;
    
    @Autowired
    private OrderService orderService;
    
    @Autowired
    private ShipmentService shipmentService;
    
    @Autowired
    private ShipperService shipperService;
	
    @GetMapping("/{orderId}/tracking")
    public ResponseEntity<?> trackOrder(@PathVariable(name = "orderId") String orderId) {
    	Map<String, Object> res = new HashMap<>();
    	
    	var order = orderService.getOrderItemByOrderId(orderId);
    	var shipment = shipmentService.getByOrderId(orderId);
    	if(shipment != null) {
    		if(shipment.getShipperId() != null) {
    			var shipper = shipperService.getById(shipment.getShipperId());
        		if(shipper != null) {
        			res.put("shipper", shipper);
        		}
        		var history = shipperService.getShipmentHistoryByIdShipment(shipment.getShipmentId());
        		if(!history.isEmpty()) {
        			res.put("historyShipment", history);
        		}
    		}
    		res.put("shipment", shipment);
    		
    	}
    	var statusText = OrderStatus.fromCode(order.getStatus());
    	res.put("statusText", statusText);
        res.put("order", order);
        if(order.getDeliveryAddressJson() != null) {
        	var addr = order.getDeliveryAddressJson();
        	var strAddress = addr.getStreet() + ", " + addr.getWardName() + ", " 
        	+ addr.getDistrictName() + ", " + addr.getProvinceName();
        	res.put("address", strAddress);
        }
        
        return ResponseEntity.ok(Map.of("data", res)); // trả về fragment HTML
    }
    @GetMapping("/detail/{orderId}")
    @ResponseBody
    public ResponseEntity<?> getOrderDetail(@PathVariable("orderId") String orderId, HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("userId");
        
        var order = orderService.getOrderItemByOrderId(orderId);
        
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body("Order not found");
        }

        if (order.getBuyerId() != userId) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body("This is not your order");
        }

        // Trả về đúng cấu trúc cho modal
        Map<String, Object> data = new HashMap<>();
        data.put("data", order);
        return ResponseEntity.ok(data);
    }
    @GetMapping("/list")
    public ResponseEntity<?> getOrders(@RequestParam("status") String status,
    	    @RequestParam("page") int page,
    	    HttpServletRequest request) {
    	var userId = (Integer) request.getAttribute("userId");
        int pageSize = 5; // mỗi lần load 10 đơn
        Map<String, Object> data = orderService.getAllByStatusUserId(userId, status, page, pageSize);

        List<OrderView> orders = (List<OrderView>) data.get("orders");
        Integer totalPages = (Integer) data.get("totalPages");
        Integer totalRows = (Integer) data.get("totalRows");

        // gửi về frontend cho AJAX
        Map<String, Object> response = Map.of(
                "orders", orders,
                "totalPages", totalPages,
                "totalRows", totalRows
        );
        return ResponseEntity.ok(response); // trả về fragment HTML
    }
}
