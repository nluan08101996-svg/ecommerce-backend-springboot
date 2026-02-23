package projectSem4.com.interceptor;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import projectSem4.com.service.JwtProvider;

@Component
public class ApiAuthInterceptor implements HandlerInterceptor {
	@Autowired
    private JwtProvider jwtProvider;
    
    private static final AntPathMatcher pathMatcher = new AntPathMatcher();
    
    private static final Map<String, List<String>> API_ROLE_PATHS = Map.of(
        "ADMIN", List.of("/api/**"),
        "SELLER", List.of("/api/orders/**","/api/**", "/api/seller/**",
        		"/api/ghn/**","/api/checkout/**", "/api/account/**",
        		"/api/refund/**", "/api/wishlist/**","/api/coupons/**","/api/client/notifications/**","/api/reviews/**",
        		"/api/client/flashsales/**"),
        "BUYER", List.of("/api/orders/**","/api/account/**","/api/cart/**",
        		"/api/checkout/**", "/api/customer/**", "/api/ghn/**", "/api/wishlist/**", 
        		"/api/registerSeller/**","/api/home/**", "/api/refund/**","/api/coupons/**",
        		"/api/client/notifications/**", "/api/reviews/**","/api/client/flashsales/**"),
        "SHIPPER", List.of("/api/shipper/**", "/api/shipment/**", "/api/shipment_history/**")
    );

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        
        // Lấy token từ header hoặc cookie
        String token = extractToken(req);
        
        if (token == null) {
            return sendJsonError(res, HttpServletResponse.SC_UNAUTHORIZED, "Missing access token");
        }
        
        // Validate token
        if (!jwtProvider.validateToken(token)) {
            return sendJsonError(res, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired token");
        }
        
        // Extract user info
        Claims claims = jwtProvider.extractAllClaims(token);
        List<String> roles = jwtProvider.getRoles(token);
        Integer userId = ((Number) claims.get("userId")).intValue();
        
        // Set attributes
        req.setAttribute("roles", roles);
        req.setAttribute("userId", userId);
        
        // Check authorization
        if (!isAuthorized(roles, path)) {
            return sendJsonError(res, HttpServletResponse.SC_FORBIDDEN, "Access denied");
        }
        
        return true;
    }
    
    private boolean isAuthorized(List<String> roles, String path) {
        for (String role : roles) {
            List<String> allowedPaths = API_ROLE_PATHS.getOrDefault(role, List.of());
            for (String pattern : allowedPaths) {
                if (pathMatcher.match(pattern, path)) {
                    return true;
                }
            }
        }
        return false;
    }
    
    private String extractToken(HttpServletRequest request) {
    	Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            System.out.println(name + " = " + request.getHeader(name));
        }
        // Ưu tiên header
        String authHeader = request.getHeader("Authorization");
        System.out.println(" Authorization: " + authHeader);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        
        
        // Fallback cookie
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("ACCESS_TOKEN".equals(c.getName())) {
                    return c.getValue();
                }
            }
        }
        return null;
    }
    
    private boolean sendJsonError(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        
        Map<String, Object> error = Map.of(
            "error", status == 401 ? "Unauthorized" : "Forbidden",
            "message", message,
            "timestamp", LocalDateTime.now().toString()
        );
        
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        res.getWriter().write(mapper.writeValueAsString(error));
        return false;
    }
}
