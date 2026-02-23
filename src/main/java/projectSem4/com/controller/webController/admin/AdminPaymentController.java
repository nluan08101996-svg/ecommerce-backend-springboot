package projectSem4.com.controller.webController.admin;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.servlet.http.HttpServletResponse;
import projectSem4.com.controller.apiController.client.AccountApiController;
import projectSem4.com.dto.OrderInfoDTO;
import projectSem4.com.dto.PaymentDTO;
import projectSem4.com.dto.PaymentDetailDTO;
import projectSem4.com.dto.PaymentStatistics;
import projectSem4.com.dto.RefundHistoryDTO;
import projectSem4.com.model.entities.Payment;
import projectSem4.com.service.PaymentService;

@Controller
@RequestMapping("admin/payments")
public class AdminPaymentController {

    private final AccountApiController accountApiController;
	@Autowired
	private PaymentService paymentService;


    AdminPaymentController(AccountApiController accountApiController) {
        this.accountApiController = accountApiController;
    }
	
	
	@GetMapping({"","/"})
	public String getMethodName(@RequestParam(name = "transactionCode", required = false) String transactionCode,
            @RequestParam(name = "paymentMethod", required = false) String paymentMethod,
            @RequestParam(name = "status", required = false) Integer status,
            @RequestParam(name = "fromDate", required = false)  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(name = "toDate", required = false)  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(name = "page", defaultValue = "1") Integer page,
            @RequestParam(name = "size", defaultValue = "10") Integer size,Model model) {
		 
			if(status == null || status == -1) {
				status = null;
			}
			if(paymentMethod == null || "ALL".equals(paymentMethod)) {
				paymentMethod = null;
			}
			
		 	var data  = paymentService.filterPaymentsByAdmin(page, size, status, paymentMethod, transactionCode, localDateToSqlDate(fromDate), localDateToSqlDate(toDate));
	        if(data != null) {
	        	model.addAllAttributes(data);
	        }
	        
	        // Tính toán statistics
	        PaymentStatistics stats = paymentService.calculatePaymentStatistics(
	           status, paymentMethod, transactionCode, localDateToSqlDate(fromDate), localDateToSqlDate(toDate)
	        );


	        model.addAttribute("totalIncome", stats.getTotalIncome());
	        model.addAttribute("totalRefund", stats.getTotalRefund());
	        model.addAttribute("totalPending", stats.getTotalPending());
	        model.addAttribute("netAmount", stats.getNetAmount());
		
		
		return "admin/payment/index";
	}
	@GetMapping("/{id}/detail")
    @ResponseBody
    public String getPaymentDetail(@PathVariable(name="id") Integer id) {
        PaymentDetailDTO detail = paymentService.getPaymentDetail(id);
        return renderDetailHtml(detail);
    }
    
//    @GetMapping("/export")
//    public void exportReport(
//            @RequestParam(name="transactionCode", required = false) String transactionCode,
//            @RequestParam(name="paymentMethod", required = false) String paymentMethod,
//            @RequestParam(name="status", required = false) Integer status,
//            @RequestParam(name="fromDate", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
//            @RequestParam(name="toDate", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate,
//            HttpServletResponse response) throws Exception {
//        
//        List<PaymentDTO> payments = paymentService.getAllPayments(
//            transactionCode, paymentMethod, status, fromDate, toDate
//        );
//        
//        paymentService.exportToExcel(payments, response);
//    }
    
    private String renderDetailHtml(PaymentDetailDTO detail) {
        StringBuilder html = new StringBuilder();
        html.append("<div class='row'>");
        html.append("<div class='col-md-6'>");
        html.append("<h6 class='text-muted'>Thông tin giao dịch</h6>");
        html.append("<table class='table table-sm'>");
        html.append("<tr><td>Mã GD:</td><td><strong>").append(detail.getTransactionCode()).append("</strong></td></tr>");
        html.append("<tr><td>Phương thức:</td><td>").append(detail.getPaymentMethod()).append("</td></tr>");
        html.append("<tr><td>Thời gian:</td><td>").append(detail.getPaymentDate()).append("</td></tr>");
        html.append("</table>");
        html.append("</div>");
        
        html.append("<div class='col-md-6'>");
        html.append("<h6 class='text-muted'>Chi tiết số tiền</h6>");
        html.append("<table class='table table-sm'>");
        html.append("<tr><td>Số tiền gốc:</td><td class='text-success font-weight-bold'>")
            .append(formatMoney(detail.getPaymentAmount())).append(" đ</td></tr>");
        
        if (detail.getRefundAmount() != null && detail.getRefundAmount().compareTo(BigDecimal.ZERO) > 0) {
            html.append("<tr><td>Đã hoàn:</td><td class='text-danger font-weight-bold'>")
                .append(formatMoney(detail.getRefundAmount())).append(" đ</td></tr>");
        }
        
        html.append("<tr class='table-active'><td><strong>Thực nhận:</strong></td><td><strong>")
            .append(formatMoney(detail.getNetAmount())).append(" đ</strong></td></tr>");
        html.append("</table>");
        html.append("</div>");
        html.append("</div>");
        
        // Orders section
        html.append("<hr>");
        html.append("<h6 class='text-muted mb-3'>Đơn hàng liên quan</h6>");
        html.append("<table class='table table-bordered table-sm'>");
        html.append("<thead class='thead-light'><tr>");
        html.append("<th>Mã đơn</th><th>Người mua</th><th>Shop</th><th>Số tiền</th><th>Trạng thái</th>");
        html.append("</tr></thead><tbody>");
        
        for (OrderInfoDTO order : detail.getOrders()) {
            html.append("<tr>");
            html.append("<td>").append(order.getOrderId()).append("</td>");
            html.append("<td>").append(order.getBuyerName()).append("</td>");
            html.append("<td>").append(order.getShopName()).append("</td>");
            html.append("<td>").append(formatMoney(order.getTotalAmount())).append(" đ</td>");
            html.append("<td>").append(getOrderStatusBadge(order.getOrderStatus())).append("</td>");
            html.append("</tr>");
        }
        
        html.append("</tbody></table>");
        
        // Refund history if exists
        if (!detail.getRefundHistory().isEmpty()) {
            html.append("<hr>");
            html.append("<h6 class='text-muted mb-3'>Lịch sử hoàn tiền</h6>");
            html.append("<table class='table table-bordered table-sm'>");
            html.append("<thead class='thead-light'><tr>");
            html.append("<th>Thời gian</th><th>Mã đơn</th><th>Số tiền</th><th>Lý do</th>");
            html.append("</tr></thead><tbody>");
            
            for (RefundHistoryDTO refund : detail.getRefundHistory()) {
                html.append("<tr>");
                html.append("<td>").append(refund.getRefundDate()).append("</td>");
                html.append("<td>").append(refund.getOrderId()).append("</td>");
                html.append("<td class='text-danger'>").append(formatMoney(refund.getAmount())).append(" đ</td>");
                html.append("<td>").append(refund.getReason()).append("</td>");
                html.append("</tr>");
            }
            
            html.append("</tbody></table>");
        }
        
        return html.toString();
    }
    
    private String formatMoney(BigDecimal amount) {
        return String.format("%,d", amount.longValue());
    }
    
    private String getOrderStatusBadge(int status) {
        String[] badges = {
            "<span class='badge badge-warning'>Chờ thanh toán</span>",
            "<span class='badge badge-info'>Chờ xử lý</span>",
            "<span class='badge badge-primary'>Đang xử lý</span>",
            "<span class='badge badge-secondary'>Đang giao</span>",
            "<span class='badge badge-danger'>Đã hủy</span>",
            "<span class='badge badge-success'>Hoàn thành</span>"
        };
        return status >= 0 && status < badges.length ? badges[status] : "N/A";
    }
    
    public static Date localDateToSqlDate(LocalDate localDate) {
        return localDate == null ? null : Date.valueOf(localDate);
    }
}
