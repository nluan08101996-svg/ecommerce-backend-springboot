package projectSem4.com.interceptor;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.model.repositories.RefreshTokenRepository;
import projectSem4.com.model.repositories.UserRepository;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.admin.ShopService;

@Component
public class WebAuthInterceptor implements HandlerInterceptor {
	@Autowired
    private JwtProvider jwtProvider;
    
    @Autowired
    private RefreshTokenRepository rTRrpo;
    
    @Autowired
    private UserRepository userRepo;
    
    @Autowired
    private ShopService shopService;
    
    private static final AntPathMatcher pathMatcher = new AntPathMatcher();
    
    private static final Map<String, List<String>> WEB_ROLE_PATHS = Map.of(
        "ADMIN", List.of(
        		"/admin/**", "/seller/**", "/api/**", "/shop/**", "/admin/notification-templates/**","/chat/**"
        		,"/registerSeller/**", "/admin/chat/**", "/admin/refunds/**"
        		),
        "SELLER", List.of(
        		"/shop/**", "/seller/**", "/orders/**", "/account/**",
        		"/admin/product/**", "/admin/script/**", "/admin/style/**", "/checkout/**","/chat/**"
				, "/admin/script/**", "/admin/style/**", "/admin/category/**",
				"/admin/coupons/**", "/seller/shipment/**","/refund/**", "/seller/chat/**"),
        "BUYER", List.of(
        		"/cart/**", "/checkout/**", "/customer/**", "/account/**"
        		, "/registerSeller/**", "/chat/**","/refund/**", "/client/chat" 
        		),
        "SHIPPER", List.of(
        		"/shipper/**"
        		)
    );

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        
        // Lấy token
        String token = extractToken(req);
        HttpSession session = req.getSession(true);
        
        List<String> roles = null;
        Integer userId = null;
        
        // Case 1: Token hợp lệ
        if (token != null && jwtProvider.validateToken(token)) {
            Claims claims = jwtProvider.extractAllClaims(token);
            roles = jwtProvider.getRoles(token);
            
            userId = ((Number) claims.get("userId")).intValue();
            
            // Lưu vào session
            session.setAttribute("roles", roles);
            session.setAttribute("userId", userId);
        }
        // Case 2: Lấy từ session
        else if (session.getAttribute("userId") != null) {
            userId = (Integer) session.getAttribute("userId");
            roles = (List<String>) session.getAttribute("roles");
            
        }
        // Case 3: Thử refresh token
        else if (tryRefreshToken(req, res)) {
            return false; // Redirect đã xử lý
        }
        // Case 4: Không có gì -> login
        else {
            res.sendRedirect("/login?expired=true");
            return false;
        }
        

       
        // Check authorization
        if (!isAuthorized(roles, path)) {
            redirectToHome(roles, res);
            return false;
        }
                // Set attributes
        req.setAttribute("roles", roles);
        req.setAttribute("userId", userId);
        if(roles.contains("SELLER")) {
        	var shop = shopService.findShopIdByOwnerUserId(userId);
        	req.setAttribute("shopId", shop);
        }
        return true;
    }
    
    private boolean isAuthorized(List<String> roles, String path) {
        for (String role : roles) {
            List<String> allowedPaths = WEB_ROLE_PATHS.getOrDefault(role, List.of());
            for (String pattern : allowedPaths) {
                if (pathMatcher.match(pattern, path)) {
                    return true;
                }
            }
        }
        return false;
    }
    
    private void redirectToHome(List<String> roles, HttpServletResponse res) throws IOException {
        for (String role : roles) {
            if (role.contains("ADMIN")) { res.sendRedirect("/admin/dashboard/"); return; }
            if (role.contains("SELLER")) { res.sendRedirect("/seller/order"); return; }
            if (role.contains("SHIPPER")) { res.sendRedirect("/shipper/shipments"); return; }
            if (role.contains("BUYER")) { res.sendRedirect("/"); return; }
        }
        res.sendRedirect("/home");
    }
    
    private String extractToken(HttpServletRequest request) {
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
    
    private boolean tryRefreshToken(HttpServletRequest req, HttpServletResponse res) throws IOException {
    	Cookie[] cookies = req.getCookies();
        if (cookies == null) return false;

        String refreshTokenValue = null;
        for (Cookie c : cookies) {
            if ("REFRESH_TOKEN".equals(c.getName())) {
                refreshTokenValue = c.getValue();
                break;
            }
        }

        if (refreshTokenValue == null) {
            return false; // Không có refresh token
        }

        // Lấy refresh token từ DB
        var tokenOpt = rTRrpo.findByToken(refreshTokenValue);
        if (tokenOpt == null) {
            return false;
        }


        // Kiểm tra token hết hạn hoặc bị thu hồi
        if (tokenOpt.isRevoked() || tokenOpt.getExpiresAt().isBefore(LocalDateTime.now())) {
            return false;
        }

        // Lấy user
        var userOpt = userRepo.findById(tokenOpt.getUserId());
        if (userOpt != null) {
            return false;
        }

        // ✅ Tạo access token mới
        String newAccessToken = jwtProvider.generateAccessToken(userOpt);
        
        // ✅ Cập nhật cookie mới cho access token
        Cookie newAccessCookie = new Cookie("ACCESS_TOKEN", newAccessToken);
        newAccessCookie.setPath("/");
        newAccessCookie.setHttpOnly(true);
        newAccessCookie.setMaxAge(15 * 60); // 15 phút
        res.addCookie(newAccessCookie);
        
        res.sendRedirect(req.getRequestURI());
        return false; // Dừng xử lý interceptor hiện tại, để request mới chạy lại
    }
}
