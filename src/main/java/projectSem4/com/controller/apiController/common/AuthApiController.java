package projectSem4.com.controller.apiController.common;

import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import projectSem4.com.dto.AuthResponse;
import projectSem4.com.dto.LoginRequest;
import projectSem4.com.dto.LogoutRequest;
import projectSem4.com.dto.RegisterRequest;
import projectSem4.com.service.AuthService;
import projectSem4.com.service.OtpService;


@RestController
@RequestMapping("/api/auth")
public class AuthApiController {
	@Autowired
    private AuthService authService;
	
	@Autowired
    private OtpService otpService;

 @PostMapping("/login")
 public ResponseEntity<?> login(@RequestBody LoginRequest request,
         							HttpServletRequest httpRequest) {
     String userAgent = httpRequest.getHeader("User-Agent");
     String ipAddress = httpRequest.getRemoteAddr();
     String deviceId = request.getDeviceId();     // thêm field này vào LoginRequest
     String deviceType = request.getDeviceType(); // thêm field này vào LoginRequest
     

    	 var rs = authService.login(request, userAgent, ipAddress, deviceId, deviceType);
    	 var success = (Boolean) rs.get("success");
    	 if(!success) {
        	 return ResponseEntity
        		        .status(HttpStatus.UNAUTHORIZED) // 401
        		        .body(Map.of(
        		            "success", false,
        		            "message", rs.get("message")
        		        ));
         }
         
         return ResponseEntity.ok(rs.get("data"));
     
     
 }

 @PostMapping("/refresh")
 public ResponseEntity<?> refresh(@RequestBody Map<String, Object> body) {
	 if(body == null) {
		 return ResponseEntity.badRequest().body(Map.of("message", "please enter data"));
	 }
	 try {
		var refreshToken = (String) body.get("refreshToken");
		if(refreshToken == null) {
			 return ResponseEntity.badRequest().body(Map.of("message", "please enter data"));
		}
		
		 var rs = authService.refreshToken(refreshToken);
			
	     return ResponseEntity.ok(rs);
	} catch (Exception e) {
		// TODO: handle exception
		e.printStackTrace();
		return ResponseEntity.badRequest().body(Map.of("message", "please enter data"));
	}
		
 }

 @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request,@RequestBody LogoutRequest req) {
	 Integer userId = (Integer) request.getAttribute("userId");
	    authService.logoutByTokenAndDevice(req.getUserId().longValue(), req.getRefreshToken(), req.getDeviceId());
	    return ResponseEntity.ok(Map.of("message","Logout success"));
    }
 @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        // Validate dữ liệu nếu muốn (email, password, etc)
        String result = authService.register(request);

        if ("OK".equals(result)) {
            // trả JSON success
            return ResponseEntity.ok(Map.of("success", true,
                "message", "Registration successful! Please log in."
            ));
        } else {
            // trả JSON lỗi
            return ResponseEntity.badRequest().body(Map.of(
            		"success", false,
                "message", result
            ));
        }
    }
 /** B1: Gửi OTP */
 @PostMapping("/forgot-password")
 public ResponseEntity<?> forgotPassword(
         @RequestParam(name = "email") String email,
         HttpServletRequest request) {

     try {
         String ua = request.getHeader("User-Agent");
         String ip = request.getRemoteAddr();

         authService.requestPasswordReset(email, ua, ip);

         return ResponseEntity.ok(Map.of(
                 "success", true,
                 "message", "OTP has been sent to your email",
                 "email", email
         ));
     } catch (Exception e) {
         return ResponseEntity.badRequest().body(Map.of(
                 "success", false,
                 "error", e.getMessage()
         ));
     }
 }
 
 @PostMapping("/verify-otp")
 public ResponseEntity<?> verifyOtp(
         @RequestParam(name  = "email") String email,
         @RequestParam(name = "otp") String otp,
         HttpSession session) {

     boolean ok = otpService.verify(email, otp);
     if (!ok) {
         return ResponseEntity.badRequest().body(Map.of(
                 "success", false,
                 "error", "Invalid or expired OTP"
         ));
     }

     String ticket = UUID.randomUUID().toString();

     session.setAttribute("OTP_TICKET_EMAIL", email.toLowerCase());
     session.setAttribute("OTP_TICKET", ticket);

     return ResponseEntity.ok(Map.of(
             "success", true,
             "message", "OTP verified successfully",
             "ticket", ticket,
             "email", email
     ));
 }
 
 /** (Optional) Check ticket hợp lệ */
 @GetMapping("/reset-password/check")
 public ResponseEntity<?> checkTicket(
         @RequestParam(name = "email") String email,
         @RequestParam(name = "ticket") String ticket,
         HttpSession session) {

     String se = (String) session.getAttribute("OTP_TICKET_EMAIL");
     String st = (String) session.getAttribute("OTP_TICKET");

     boolean valid = email != null
             && ticket != null
             && email.equalsIgnoreCase(String.valueOf(se))
             && ticket.equals(String.valueOf(st));

     return ResponseEntity.ok(Map.of(
             "success", true,
             "otpVerified", valid
     ));
 }
 
 /** B3: Reset password */
 @PostMapping("/reset-password")
 public ResponseEntity<?> resetPassword(
         @RequestParam(name =  "email") String email,
         @RequestParam(name =  "password") String password,
         @RequestParam(name = "confirmPassword") String confirmPassword,
         @RequestParam(name = "ticket") String ticket,
         HttpSession session) {

//     String se = (String) session.getAttribute("OTP_TICKET_EMAIL");
//     String st = (String) session.getAttribute("OTP_TICKET");

//     boolean otpVerified = email.equalsIgnoreCase(String.valueOf(se))
//             && ticket.equals(String.valueOf(st));

//     if (!otpVerified) {
//         return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
//                 "success", false,
//                 "error", "OTP verification required"
//         ));
//     }

     try {
         authService.updatePasswordAfterOtpVerified(
                 email, password, confirmPassword
         );

         // cleanup
         session.removeAttribute("OTP_TICKET_EMAIL");
         session.removeAttribute("OTP_TICKET");

         return ResponseEntity.ok(Map.of(
                 "success", true,
                 "message", "Password has been reset successfully"
         ));
     } catch (Exception e) {
         return ResponseEntity.badRequest().body(Map.of(
                 "success", false,
                 "error", e.getMessage()
         ));
     }
 }
}
