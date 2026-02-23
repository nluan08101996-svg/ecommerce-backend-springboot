package projectSem4.com.controller.apiController.seller;

import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import projectSem4.com.dto.RegisterSalesDTO;
import projectSem4.com.service.seller.RegisterSellingService;

@RestController
@RequestMapping("/api/registerSeller")
public class RegisterSellingApiController {

    private final RegisterSellingService registerSellingService;

    public RegisterSellingApiController(RegisterSellingService registerSellingService) {
        this.registerSellingService = registerSellingService;
    }

    @PostMapping("/create")
    public ResponseEntity<?> createShop(@RequestBody RegisterSalesDTO dto, HttpServletRequest request) {
        Map<String, Object> result = registerSellingService.createShop(dto, request);

        if (!(boolean) result.get("success")) {
            return ResponseEntity.badRequest().body(result);
        }
        var session = request.getSession(false);
        if(session != null) {
        	List<String> roles = (List<String>) session.getAttribute("roles");
        	roles.add("SELLER");
        	session.setAttribute("roles", roles);
        }

        return ResponseEntity.ok(result);
    }
}
