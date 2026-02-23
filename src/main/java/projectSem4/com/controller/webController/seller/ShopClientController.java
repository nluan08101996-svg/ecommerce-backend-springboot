package projectSem4.com.controller.webController.seller;

import java.util.*;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import projectSem4.com.dto.FlashSaleForProductDTO;
import projectSem4.com.model.modelViews.ProductCartView;
import projectSem4.com.model.modelViews.ShopView;
import projectSem4.com.service.admin.FlashSaleItemService;
import projectSem4.com.service.admin.ShopService;
import projectSem4.com.service.client.HomeService;
import projectSem4.com.service.client.ShopFollowerService;

@Controller
@RequestMapping("/shop")
public class ShopClientController {

    @Autowired
    private ShopService shopService;

    @Autowired
    private HomeService homeService;

    @Autowired
    private FlashSaleItemService flashSaleItemService;

    @Autowired
    private ShopFollowerService shopFollowerService;

    private static final long FOLLOW_COOLDOWN_MS = 3000; // 3s

    // =================== VIEW SHOP PAGE ===================

    @GetMapping("/{id}")
    public String viewShop(
            @PathVariable("id") int shopId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "24") int size,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "sort", defaultValue = "popular") String sort,
            Model model,
            HttpSession session
    ) {

        Map<String, Object> data = shopService.getShopClientPage(shopId, page, size, search, sort);

        if (data == null || data.containsKey("error")) {
            model.addAttribute("error", data != null ? data.get("error") : "Shop not found");
            return "client/shop/not-found";
        }

        model.addAllAttributes(data);

        // ====== products đang là ProductCartView ======
        @SuppressWarnings("unchecked")
        List<ProductCartView> products = (List<ProductCartView>) data.get("products");
        if (products == null) products = List.of();

        // ====== lấy productIds ======
        Set<Integer> productIds = products.stream()
                .map(ProductCartView::getProductID)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // ====== priceMap y hệt HomeService ======
        Map<Integer, Double> priceMap = homeService.buildMinPriceMapByIds(productIds);

        // ====== flashSale override giống HomeController ======
        Map<Integer, FlashSaleForProductDTO> flashSaleMap = new HashMap<>();
        for (Integer pid : productIds) {
            FlashSaleForProductDTO dto = flashSaleItemService.getActiveFlashSaleByProductId(pid);
            if (dto != null) {
                flashSaleMap.put(pid, dto);
                if (dto.getSalePrice() != null) {
                    priceMap.put(pid, dto.getSalePrice());
                }
            }
        }

        model.addAttribute("priceMap", priceMap);
        model.addAttribute("flashSaleMap", flashSaleMap);

        model.addAttribute("currentPage", page);
        model.addAttribute("search", search);
        model.addAttribute("size", size);
        model.addAttribute("sort", sort);

        // =================== FOLLOW STATE giống productdetails ===================
        ShopView shop = (ShopView) data.get("shop");

        Integer userId = readInt(session.getAttribute("userId"));
        boolean following = (userId != null && shop != null) && shopFollowerService.isFollowing(shop.getShopId(), userId);
        int followers = (shop != null) ? shopFollowerService.countFollowers(shop.getShopId()) : 0;

        // =================== CÁCH 1: isOwnerShop (session.shopId) ===================
        Integer sessionShopId = readInt(session.getAttribute("shopId")); // bạn nói đã lưu shopid vào session
        boolean isOwnerShop = (shop != null && sessionShopId != null && sessionShopId.equals(shop.getShopId()));

        model.addAttribute("following", following);
        model.addAttribute("followers", followers);
        model.addAttribute("isOwnerShop", isOwnerShop);

        return "seller/index"; // <-- bạn nhớ đặt đúng đường dẫn view
    }

    // =================== FOLLOW / UNFOLLOW (NORMAL REDIRECT) ===================

    @PostMapping("/{id}/follow")
    public String followShop(
            @PathVariable("id") int shopId,
            HttpSession session,
            HttpServletRequest request,
            RedirectAttributes ra
    ) {
        // Anti-spam
        String spamMsg = checkCooldownMsg(session, "FOLLOW_SHOP_" + shopId, FOLLOW_COOLDOWN_MS);
        if (spamMsg != null) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", spamMsg);
            return "redirect:" + request.getHeader("Referer");
        }

        Integer userId = readInt(session.getAttribute("userId"));
        if (userId == null) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", "Bạn cần đăng nhập để theo dõi shop.");
            return "redirect:/login?redirect=/shop/" + shopId;
        }

        // chặn chủ shop tự follow chính mình (backend)
        Integer sessionShopId = readInt(session.getAttribute("shopId"));
        if (sessionShopId != null && sessionShopId == shopId) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", "Bạn là chủ shop nên không thể theo dõi chính shop của mình.");
            return "redirect:/shop/" + shopId;
        }

        Map<String, Object> result = shopFollowerService.followShop(shopId, userId);

        ra.addFlashAttribute("toastType", Boolean.TRUE.equals(result.get("success")) ? "success" : "danger");
        ra.addFlashAttribute("toastMsg", String.valueOf(result.getOrDefault("message", "Không thể theo dõi shop.")));

        return "redirect:/shop/" + shopId;
    }

    @PostMapping("/{id}/unfollow")
    public String unfollowShop(
            @PathVariable("id") int shopId,
            HttpSession session,
            HttpServletRequest request,
            RedirectAttributes ra
    ) {
        // Anti-spam
        String spamMsg = checkCooldownMsg(session, "UNFOLLOW_SHOP_" + shopId, FOLLOW_COOLDOWN_MS);
        if (spamMsg != null) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", spamMsg);
            return "redirect:" + request.getHeader("Referer");
        }

        Integer userId = readInt(session.getAttribute("userId"));
        if (userId == null) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", "Bạn cần đăng nhập để bỏ theo dõi shop.");
            return "redirect:/login?redirect=/shop/" + shopId;
        }

        // chặn chủ shop tự unfollow (không cần thiết nhưng để đồng bộ)
        Integer sessionShopId = readInt(session.getAttribute("shopId"));
        if (sessionShopId != null && sessionShopId == shopId) {
            ra.addFlashAttribute("toastType", "warning");
            ra.addFlashAttribute("toastMsg", "Bạn là chủ shop.");
            return "redirect:/shop/" + shopId;
        }

        Map<String, Object> result = shopFollowerService.unfollowShop(shopId, userId);

        ra.addFlashAttribute("toastType", Boolean.TRUE.equals(result.get("success")) ? "success" : "danger");
        ra.addFlashAttribute("toastMsg", String.valueOf(result.getOrDefault("message", "Không thể bỏ theo dõi shop.")));

        return "redirect:/shop/" + shopId;
    }

    // =================== HELPERS ===================

    private Integer readInt(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Integer) return (Integer) obj;
        if (obj instanceof Long) return ((Long) obj).intValue();
        if (obj instanceof String) {
            try { return Integer.parseInt((String) obj); } catch (Exception ignored) {}
        }
        return null;
    }

    private String checkCooldownMsg(HttpSession session, String keySuffix, long cooldownMs) {
        String key = "COOLDOWN_" + keySuffix;

        Long last = (Long) session.getAttribute(key);
        long now = System.currentTimeMillis();

        if (last != null) {
            long diff = now - last;
            if (diff < cooldownMs) {
                long retryAfter = cooldownMs - diff;
                double sec = Math.ceil(retryAfter / 1000.0);
                return "Bạn thao tác quá nhanh. Vui lòng thử lại sau " + (int) sec + "s.";
            }
        }
        session.setAttribute(key, now);
        return null;
    }
}
