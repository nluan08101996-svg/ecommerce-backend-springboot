package projectSem4.com.interceptor;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.admin.ShopService;

@Component
public class CheckLoginInterceptor implements HandlerInterceptor {
	
	@Autowired
    private JwtProvider jwtProvider;
	
	@Autowired
	private ShopService shopService;
	
    @Override
    public boolean preHandle(HttpServletRequest req,
                             HttpServletResponse res,
                             Object handler) {
    	String path = req.getRequestURI().substring(req.getContextPath().length());
        HttpSession session = req.getSession(false);
        if(session == null) {
        	session = req.getSession(); 
        }
        // Đã có session → coi như đã login
        if (session.getAttribute("userId") != null) {
            req.setAttribute("isAuthenticated", true);
            req.setAttribute("isLogin", true);
            
            return true;
        }

        // Chưa có session → kiểm tra JWT
        String token = extractToken(req);
        if (token != null && jwtProvider.validateToken(token)) {

            Claims claims = jwtProvider.extractAllClaims(token);
            Integer userId = ((Number) claims.get("userId")).intValue();
            List<String> roles = jwtProvider.getRoles(token);

            if(roles.contains("SELLER")) {
            	var shop = shopService.findShopIdByOwnerUserId(userId);
            	session.setAttribute("shopId", shop);
            }
            // 👉 CẤP SESSION
            session.setAttribute("userId", userId);
            session.setAttribute("roles", roles);
            
            
            req.setAttribute("isLogin", true);
        } else {
            req.setAttribute("isLogin", false);
        }

        return true; // ❗ KHÔNG chặn, KHÔNG redirect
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
}
