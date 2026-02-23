package projectSem4.com.controller.webController.admin;


import projectSem4.com.dto.AnalyticsDTO;
import projectSem4.com.dto.DateRange;
import projectSem4.com.service.admin.AnalyticsService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Controller
@RequestMapping("/admin/analytics")
public class AdminAnalyticsController {

    @Autowired
    private AnalyticsService analyticsService;

    /**
     * Main analytics page
     */
    @GetMapping
    public String analyticsPage(
            @RequestParam(name = "range", required = false, defaultValue = "week") String range,
            @RequestParam(name = "periodType", required = false, defaultValue = "day") String periodType,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            Model model) {
        
        // Determine date range
        if (startDate == null || endDate == null) {
            var dateRange = analyticsService.getDateRange(range);
            startDate = dateRange.getStartDate();
            endDate = dateRange.getEndDate();
        }
        
        // Get analytics data
        AnalyticsDTO analytics = analyticsService.getAnalytics(startDate, endDate, periodType);
        
        // Calculate growth
        Double revenueGrowth = analyticsService.calculateGrowth(startDate, endDate);
        
        // Add to model
        model.addAttribute("analytics", analytics);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("range", range);
        model.addAttribute("periodType", periodType);
//        model.addAttribute("revenueGrowth", String.format("%.2f", revenueGrowth));
        model.addAttribute("revenueGrowth", revenueGrowth);
        model.addAttribute("revenueGrowthFormatted",
                String.format("%.2f", revenueGrowth));
        
        return "admin/analytic/index";
    }

    /**
     * API endpoint for real-time chart updates
     */
    @GetMapping("/api/revenue-chart")
    @ResponseBody
    public ResponseEntity<?> getRevenueChartData(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "day") String periodType) {
        
        var dateRange = new DateRange(startDate, endDate);
        var chartData = analyticsService.getAnalytics(startDate, endDate, periodType).getRevenueChartData();
        
        return ResponseEntity.ok(chartData);
    }

    /**
     * Export analytics report to Excel
     */
    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        
        // Get data
        var topProducts = analyticsService.getTopProductsForExport(startDate, endDate);
        var topShops = analyticsService.getTopShopsForExport(startDate, endDate);
        
        // Generate Excel (you need to implement ExcelExportService)
        // byte[] excelBytes = excelExportService.generateAnalyticsReport(topProducts, topShops);
        
        // For now, return empty response
        byte[] excelBytes = new byte[0];
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", 
            "analytics_" + startDate + "_to_" + endDate + ".xlsx");
        
        return new ResponseEntity<>(excelBytes, headers, HttpStatus.OK);
    }

    /**
     * Export analytics report to PDF
     */
    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        
        // Similar to Excel export but generate PDF
        byte[] pdfBytes = new byte[0];
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", 
            "analytics_" + startDate + "_to_" + endDate + ".pdf");
        
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }

    /**
     * Get comparison data (current vs previous period)
     */
    @GetMapping("/comparison")
    @ResponseBody
    public ResponseEntity<?> getComparisonData(
    		@RequestParam(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
    		@RequestParam(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        
        // Current period
        var currentData = analyticsService.getAnalytics(startDate, endDate, "day");
        
        // Previous period
        long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate);
        LocalDate prevEndDate = startDate.minusDays(1);
        LocalDate prevStartDate = prevEndDate.minusDays(daysBetween);
        var previousData = analyticsService.getAnalytics(prevStartDate, prevEndDate, "day");
        
        // Create comparison object
        var comparison = new java.util.HashMap<String, Object>();
        comparison.put("current", currentData);
        comparison.put("previous", previousData);
        comparison.put("revenueGrowth", analyticsService.calculateGrowth(startDate, endDate));
        
        return ResponseEntity.ok(comparison);
    }
}