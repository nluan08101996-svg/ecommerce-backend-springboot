package projectSem4.com.controller.webController.common;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.fasterxml.jackson.databind.ObjectMapper;

import projectSem4.com.dto.AuthResponse;
import projectSem4.com.dto.LoginRequest;
import projectSem4.com.dto.RegisterRequest;
import projectSem4.com.model.entities.RefreshToken;
import projectSem4.com.model.entities.User;
import projectSem4.com.model.repositories.UserRepository;
import projectSem4.com.service.AuthService;
import projectSem4.com.service.JwtProvider;
import projectSem4.com.service.TokenDeviceService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.shipper.ShipperService;

@Controller
public class LoginController {

    private final AuthService authService;
	@Autowired
    private ShopService shopService;

    @Autowired
    private ShipperService shipperService;

    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private TokenDeviceService tokenDeviceService;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    public LoginController(AuthService authService) {
        this.authService = authService;
    }

    // =================== GET /login ===================
    @GetMapping("/login")
	public String loginPage(Model model, HttpServletRequest request, HttpServletResponse response,
                            @RequestParam(value = "redirect", required = false) String redirect) {

        HttpSession session = request.getSession(false);
		if(session == null) {
			session = request.getSession(true);
		}

        if (redirect != null) request.getSession(true).setAttribute("redirectAfterLogin", redirect);

        // --- 2️⃣ JWT check ---
        Cookie[] cookies = request.getCookies();
        String accessToken = null, refreshToken = null;
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("ACCESS_TOKEN".equals(c.getName())) accessToken = c.getValue();
                if ("REFRESH_TOKEN".equals(c.getName())) refreshToken = c.getValue();
            }
        }

        if (accessToken != null && jwtProvider.validateToken(accessToken)) {
        	
        	var claim = jwtProvider.extractAllClaims(accessToken);
        	var userId = (Integer) claim.get("userId");
        	var roles = (List<String>) claim.get("roles");
            session.setAttribute("userId", userId);
            session.setAttribute("roles", roles);

            return redirectByRole(userId, roles, session);
        }

        // 3️⃣ Refresh token
        if (refreshToken != null) {
            try {
                RefreshToken rt = tokenDeviceService.getByToken(refreshToken);
                if (rt != null && !rt.isRevoked() && rt.getExpiresAt().isAfter(LocalDateTime.now())) {
                    User user = userRepo.findById(rt.getUserId());
                    if (user != null) {
                        String newAccess  = jwtProvider.generateAccessToken(user);
                        String newRefresh = jwtProvider.generateRefreshToken(user);

                        tokenDeviceService.createOrUpdateRefreshToken(
                                user.getUserId(), newRefresh, LocalDateTime.now().plusDays(7), rt.getDeviceId()
                        );

                        response.addCookie(cookieWith("ACCESS_TOKEN", newAccess, 60 * 15));
                        response.addCookie(cookieWith("REFRESH_TOKEN", newRefresh, 60 * 60 * 24 * 7));

                        session = request.getSession(true);
                        Integer userIdInt = user.getUserId().intValue();
                        session.setAttribute("userId", userIdInt);
                        List<String> roles = Arrays.asList(user.getRoleId().toString());
                        session.setAttribute("roles", roles);

                        return redirectByRole(userIdInt, roles, session);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // 4️⃣ Chuẩn bị model cho view login
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        if (!model.containsAttribute("activeTab")) {
            model.addAttribute("activeTab", "login");
        }
        if (!model.containsAttribute("loginRequest")) {
            model.addAttribute("loginRequest", new LoginRequest());
        }

        // Flag để layout ẩn ô search
        if (!model.containsAttribute("hideSearch")) {
            model.addAttribute("hideSearch", true);
        }

        return "client/common/login";
    }

    // =================== POST /login (nếu dùng) ===================
    @PostMapping("/login")
    public String loginSubmit(@ModelAttribute LoginRequest req,
                              HttpServletRequest request,
                              HttpServletResponse response,
                              Model model,
                              RedirectAttributes ra) {
        try {
            var rs = authService.login(
                    req,
                    request.getHeader("User-Agent"),
                    request.getRemoteAddr(),
                    "WEB",
                    "WEB_BROWSER"
            );
            AuthResponse auth = null;
            var success = (Boolean) rs.get("success");
       	 	if(!success) {
       	 		auth = (AuthResponse) rs.get("data");
            }
            
          

            if (auth == null) {
                ra.addFlashAttribute("error", "Invalid email or password");
                ra.addFlashAttribute("activeTab", "login");
                return "redirect:/login";
            }

            HttpSession session = request.getSession(true);
            Integer userId = auth.getUserId();
            session.setAttribute("userId", userId);
            session.setAttribute("roles", auth.getRoles());

            response.addCookie(cookieWith("ACCESS_TOKEN", auth.getAccessToken(), 60 * 15));
            response.addCookie(cookieWith("REFRESH_TOKEN", auth.getRefreshToken(), 60 * 60 * 24 * 7));

            String redirectAfter = (String) session.getAttribute("redirectAfterLogin");
            if (redirectAfter != null) {
                session.removeAttribute("redirectAfterLogin");
                return "redirect:" + redirectAfter;
            }

            return redirectByRole(userId, auth.getRoles(), session);

        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("activeTab", "login");
            model.addAttribute("hideSearch", true);
            model.addAttribute("loginRequest", req);
            if (!model.containsAttribute("registerRequest")) {
                model.addAttribute("registerRequest", new RegisterRequest());
            }
            return "client/common/login";
        }
    }

    // =================== POST /do-login (form đang dùng) ===================
    @PostMapping("/do-login")
    public String doLogin(@RequestParam("user-email") String email,
                          @RequestParam("user-password") String password,
                          HttpServletRequest request,
                          RedirectAttributes ra,
                          HttpSession session,
                          HttpServletResponse response) {

        LoginRequest req = new LoginRequest();
        req.setEmail(email);
        req.setPassword(password);

        String userAgent  = request.getHeader("User-Agent");
        String ipAddress  = request.getRemoteAddr();
        String deviceId   = session.getId();
        String deviceType = "WEB_BROWSER";

        AuthResponse auth = null;
        try {
        	var rs = authService.login(req, userAgent, ipAddress, deviceId, deviceType);
          
            var success = (Boolean) rs.get("success");
       	 	if(success) {
       	 		auth = (AuthResponse) rs.get("data");
            } 
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error",
                    ex.getMessage() != null ? ex.getMessage() : "Invalid email or password");
            ra.addFlashAttribute("activeTab", "login");
            return "redirect:/login";
        }

        if (auth == null) {
            ra.addFlashAttribute("error", "Invalid email or password");
            ra.addFlashAttribute("activeTab", "login");
            return "redirect:/login";
        }

        Integer userId = auth.getUserId();
        session.setAttribute("userId", userId);
        String role = (auth.getRoles() != null && !auth.getRoles().isEmpty())
                ? String.valueOf(auth.getRoles().get(0)).toUpperCase()
                : "";

        session.setAttribute("role", role);
        session.setAttribute("roles", auth.getRoles());
        session.setAttribute("accessToken", auth.getAccessToken());
        session.setAttribute("refreshToken", auth.getRefreshToken());
		response.addCookie(cookieWith("ACCESS_TOKEN", auth.getAccessToken(), 60 * 60));
        response.addCookie(cookieWith("REFRESH_TOKEN", auth.getRefreshToken(), 60 * 60 * 24 * 7));

        return redirectByRole(userId, auth.getRoles(), session);
    }

    // =================== GET /register (chỉ để mở tab Register) ===================
    @GetMapping("/register")
    public String registerPage(Model model) {
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        model.addAttribute("activeTab", "register");
        model.addAttribute("hideSearch", true);
        if (!model.containsAttribute("loginRequest")) {
            model.addAttribute("loginRequest", new LoginRequest());
        }
        return "client/common/login";
    }

    // =================== POST /register ===================
    @PostMapping("/register")
    public String handleRegister(
            @Valid @ModelAttribute("registerRequest") RegisterRequest requestDto,
            BindingResult binding,
            Model model,
            RedirectAttributes ra) {

        // ❌ Lỗi validate -> ở lại trang login, tab Register
        if (binding.hasErrors()) {
            model.addAttribute("registerError", "Please check your input");
            model.addAttribute("activeTab", "register");
            model.addAttribute("hideSearch", true);
            if (!model.containsAttribute("loginRequest")) {
                model.addAttribute("loginRequest", new LoginRequest());
            }
            return "client/common/login";
        }

        String result = authService.register(requestDto);

        // ✅ Đăng ký thành công -> redirect /login, mở tab Login + message
        if ("OK".equals(result)) {
            ra.addFlashAttribute("registerSuccess", "Registration successful! Please log in.");
            ra.addFlashAttribute("activeTab", "login");
            return "redirect:/login";
        }

        // ❌ Lỗi nghiệp vụ (email trùng, v.v.) -> ở lại trang login, tab Register
        model.addAttribute("registerRequest", requestDto);
        model.addAttribute("registerError", result);
        model.addAttribute("activeTab", "register");
        model.addAttribute("hideSearch", true);
        if (!model.containsAttribute("loginRequest")) {
            model.addAttribute("loginRequest", new LoginRequest());
        }
        return "client/common/login";
    }

    // =================== REDIRECT BY ROLE ===================
    private String redirectByRole(Integer userId, List<String> roles, HttpSession session) {
        try {
			if (roles == null || roles.isEmpty()) {
				return "redirect:/login";
			}

			// Chuẩn hóa roles để check dễ
			List<String> normRoles = roles.stream().filter(Objects::nonNull).map(r -> String.valueOf(r).toUpperCase())
					.toList();

			boolean isAdmin = normRoles.stream().anyMatch(r -> r.contains("ADMIN"));
			boolean isSeller = normRoles.stream().anyMatch(r -> r.contains("SELLER"));
			boolean isBuyer = normRoles.stream().anyMatch(r -> r.contains("BUYER"));
			boolean isShipper = normRoles.stream().anyMatch(r -> r.contains("SHIPPER"));

			// ✅ Nếu là ADMIN hoặc SELLER thì đều check shopId và lưu nếu có
			if (isAdmin || isSeller) {
				try {
                    int shopId = shopService.getShopIdByUser(userId);
					if (shopId > 0) {
						session.setAttribute("shopId", shopId);
					} else {
						session.removeAttribute("shopId");
					}
				} catch (Exception ignored) {
					// Nếu service lỗi thì không crash redirect
				}
			}

			// ✅ Ưu tiên ADMIN trước (nếu có cả ADMIN+SELLER)
			if (isAdmin) {
				return "redirect:/admin/dashboard";
			}

			if (isSeller) {
                    return "redirect:/seller/profile";
			}

			if (isBuyer) {
                    return "redirect:/home";
			}

			if (isShipper) {
                    int shipperId = shipperService.getByIdUser(userId).getShipperId();
                    session.setAttribute("shipperId", shipperId);
					return "redirect:/shipper/shipments";
				}

                    return "redirect:/logout";

        } catch (Exception e) {
            e.printStackTrace();
            return "redirect:/home";
        }
    }

    // =================== COOKIE HELPER ===================
    private Cookie cookieWith(String name, String value, int maxAgeSeconds) {
        Cookie cookie = new Cookie(name, value);
        cookie.setHttpOnly(true);
	    cookie.setSecure(true); // bắt buộc nếu chạy HTTPS
        cookie.setPath("/");
        cookie.setMaxAge(maxAgeSeconds);

	    // Custom SameSite
	    cookie.setAttribute("SameSite", "Lax"); 
        return cookie;
    }

    // =================== LOGOUT ===================
    @GetMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        Integer userId = null;

        if (session != null && session.getAttribute("userId") != null) {
            userId = (Integer) session.getAttribute("userId");
        }

        // 1️⃣ Thu hồi refresh token & devices
        if (userId != null) {
            tokenDeviceService.revokeAllTokensAndDevices(userId);
        }

        // 2️⃣ Xóa session
        if (session != null) {
            session.invalidate();
        }

        // 3️⃣ Xóa cookie JWT
        Cookie clearAccess = new Cookie("ACCESS_TOKEN", null);
        clearAccess.setHttpOnly(true);
        clearAccess.setPath("/");
        clearAccess.setMaxAge(0);

        Cookie clearRefresh = new Cookie("REFRESH_TOKEN", null);
        clearRefresh.setHttpOnly(true);
        clearRefresh.setPath("/");
        clearRefresh.setMaxAge(0);

        response.addCookie(clearAccess);
        response.addCookie(clearRefresh);

        return "redirect:/login";
    }
}
