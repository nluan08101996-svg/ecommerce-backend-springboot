package projectSem4.com.controller.webController.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import projectSem4.com.dto.ConversationSidebarDTO;
import projectSem4.com.model.entities.Conversation;
import projectSem4.com.model.entities.Message;
import projectSem4.com.model.repositories.ConversationRepository;
import projectSem4.com.model.repositories.ProductRepository;
import projectSem4.com.service.ChatService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/chat")
public class CommonChatController {

    private final ChatService chatService;
    private final ProductRepository productRepo;
    @Autowired
    private ConversationRepository conversationRepo;

    public CommonChatController(ChatService chatService, ProductRepository productRepo) {
        this.chatService = chatService;
        this.productRepo = productRepo;
    }

    // ====================== Helpers ======================

    /**
     * ✅ IMPORTANT:
     * - Do NOT inject HttpSession in controller args for AJAX/JSON endpoints
     * - Always use request.getSession(false) to avoid creating session after response committed
     */
    private Integer getCurrentUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false); // ✅ do not create
        if (session == null) return null;

        Object obj = session.getAttribute("userId");
        if (obj == null) return null;

        if (obj instanceof Integer) return (Integer) obj;
        if (obj instanceof Number) return ((Number) obj).intValue();

        if (obj instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (Exception ignored) {}
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> ok(Object data) {
        return ResponseEntity.ok(Map.of("success", true, "data", data));
    }

    private ResponseEntity<Map<String, Object>> fail(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("success", false, "message", message));
    }

    private ResponseEntity<Map<String, Object>> unauthorized() {
        return fail(HttpStatus.UNAUTHORIZED, "User is not logged in");
    }

    private Map<String, Object> messageToMap(Message m) {
        Map<String, Object> map = new HashMap<>();
        map.put("messageId", m.getMessageId());
        map.put("conversationId", m.getConversationId());
        map.put("senderId", m.getSenderId());
        map.put("content", m.getContent());
        map.put("createdAt", m.getCreatedAt());
        map.put("isRead", m.getIsRead());
        map.put("mediaUrl", m.getMediaUrl());
        map.put("mediaType", m.getMediaType());
        return map;
    }

    // ====================== LIST CONVERSATIONS ======================

//    @GetMapping(value = "/list", produces = MediaType.APPLICATION_JSON_VALUE)
//    @ResponseBody
//    public ResponseEntity<?> getAllMyConversations(HttpServletRequest request) {
//        Integer userId = getCurrentUserId(request);
//        if (userId == null) return unauthorized();
//
//        try {
//            List<Conversation> list = chatService.getAllConversationsForUser(userId);
//            List<Map<String, Object>> data = list.stream().map(c -> {
//                Map<String, Object> m = new HashMap<>();
//                m.put("conversationId", c.getConversationId());
//                m.put("type", c.getType());
//                m.put("relatedId", c.getRelatedId());
//                m.put("createdAt", c.getCreatedAt());
//                return m;
//            }).collect(Collectors.toList());
//
//            return ok(data);
//        } catch (Exception e) {
//            e.printStackTrace();
//            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load conversations");
//        }
//    }
    @GetMapping(value = "/list", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getAllMyConversations(HttpServletRequest request) {
        Integer userId = getCurrentUserId(request);  // Lấy userId từ session
        if (userId == null) return unauthorized();  // Nếu không có userId, trả về Unauthorized

        try {
            // Lọc cuộc hội thoại mà người dùng tham gia
            List<Conversation> list = conversationRepo.findAllByUserId(userId);
            List<Map<String, Object>> data = list.stream().map(c -> {
                Map<String, Object> m = new HashMap<>();
                m.put("conversationId", c.getConversationId());
                m.put("type", c.getType());
                m.put("relatedId", c.getRelatedId());
                m.put("createdAt", c.getCreatedAt());
                return m;
            }).collect(Collectors.toList());

            return ok(data);  // Trả về danh sách cuộc hội thoại
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load conversations");
        }
    }


    @GetMapping(value = "/list/buyer-seller", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getBuyerSellerConversations(HttpServletRequest request) {
        Integer userId = getCurrentUserId(request);
        if (userId == null) return unauthorized();

        try {
            List<ConversationSidebarDTO> sidebarConversations = chatService.getSidebarConversations(userId);
            List<Map<String, Object>> data = sidebarConversations.stream().map(c -> {
                Map<String, Object> m = new HashMap<>();
                m.put("conversationId", c.getConversationId());
                m.put("title", c.getTitle());  // Đảm bảo rằng title là tên người mua
                m.put("avatarUrl", c.getAvatarUrl());
                m.put("lastMessageAt", c.getLastMessageAt());
                m.put("lastMessagePreview", c.getLastMessagePreview());
                m.put("unreadCount", c.getUnreadCount());
                return m;
            }).collect(Collectors.toList());

            return ok(data);
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load buyer-seller conversations");
        }
    }

    @GetMapping(value = "/list/seller-admin", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getSellerAdminConversations(HttpServletRequest request) {
        Integer userId = getCurrentUserId(request);
        if (userId == null) return unauthorized();

        try {
            List<Conversation> list = chatService.getSellerAdminConversations(userId);
            List<Map<String, Object>> data = list.stream().map(c -> {
                Map<String, Object> m = new HashMap<>();
                m.put("conversationId", c.getConversationId());
                m.put("type", c.getType());
                m.put("relatedId", c.getRelatedId());
                m.put("createdAt", c.getCreatedAt());
                return m;
            }).collect(Collectors.toList());

            return ok(data);
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load seller-admin conversations");
        }
    }

    // ====================== START CONVERSATIONS ======================

    /** Buyer ↔ Seller */
    @PostMapping(value = "/start/buyer-seller", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> startBuyerSellerChat(
            @RequestParam("sellerId") Integer sellerId,
            @RequestParam(value = "productId", required = false) Integer productId,
            HttpServletRequest request) {

        Integer buyerId = getCurrentUserId(request);
        if (buyerId == null) return unauthorized();
        if (sellerId == null || sellerId < 1) return fail(HttpStatus.BAD_REQUEST, "sellerId is required");

        try {
            Conversation conv = chatService.startBuyerSellerChat(buyerId, sellerId, productId);
            if (conv == null || conv.getConversationId() == null) {
                return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot create conversation");
            }

            Map<String, Object> data = new HashMap<>();
            data.put("conversationId", conv.getConversationId());
            data.put("type", conv.getType());
            data.put("relatedId", conv.getRelatedId());
            data.put("createdAt", conv.getCreatedAt());

            return ok(data);
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot start chat");
        }
    }

    @PostMapping(value = "/start/seller-admin", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> startSellerAdminChat(HttpServletRequest request) {

        Integer sellerId = getCurrentUserId(request);
        if (sellerId == null) return unauthorized();

        try {
            Integer adminId = chatService.findDefaultAdminId(); // tìm theo role ADMIN
            if (adminId == null) {
                return fail(HttpStatus.NOT_FOUND, "No ADMIN user found");
            }

            Conversation conv = chatService.startSellerAdminChat(sellerId, adminId, null);
            if (conv == null || conv.getConversationId() == null) {
                return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot create conversation");
            }

            Map<String, Object> data = new HashMap<>();
            data.put("conversationId", conv.getConversationId());
            data.put("type", conv.getType());
            data.put("relatedId", conv.getRelatedId());
            data.put("createdAt", conv.getCreatedAt());

            return ok(data);

        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot start chat");
        }
    }

    // =========================== MESSAGES ============================

    @GetMapping(value = "/{conversationId}/messages", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getMessages(
            @PathVariable("conversationId") Integer conversationId,
            HttpServletRequest request) {

        Integer currentUserId = getCurrentUserId(request);
        if (currentUserId == null) return unauthorized();
        if (conversationId == null || conversationId < 1) return fail(HttpStatus.BAD_REQUEST, "Invalid conversationId");

        try {
            List<Message> messages = chatService.getMessages(conversationId, currentUserId);
            List<Map<String, Object>> data = messages.stream().map(this::messageToMap).collect(Collectors.toList());
            return ok(data);
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load messages");
        }
    }

    @GetMapping(value = "/{conversationId}/messages/new", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getNewMessages(
            @PathVariable("conversationId") Integer conversationId,
            @RequestParam(value = "after", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime after,
            HttpServletRequest request) {

        Integer currentUserId = getCurrentUserId(request);
        if (currentUserId == null) return unauthorized();
        if (conversationId == null || conversationId < 1) return fail(HttpStatus.BAD_REQUEST, "Invalid conversationId");

        if (after == null) after = LocalDateTime.of(1970, 1, 1, 0, 0);

        try {
            List<Message> messages = chatService.getNewMessages(conversationId, after, currentUserId);
            List<Map<String, Object>> data = messages.stream().map(this::messageToMap).collect(Collectors.toList());
            return ok(data);
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load new messages");
        }
    }

    // ===================== SEND (AUTO CREATE) =====================

    @PostMapping(
            value = "/send",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseBody
    public ResponseEntity<?> sendMessageAutoCreate(
            @RequestParam("type") String type,
            @RequestParam(value = "sellerId", required = false) Integer sellerId,
            @RequestParam(value = "adminId", required = false) Integer adminId,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "mediaFile", required = false) MultipartFile mediaFile,
            HttpServletRequest request) {

        Integer currentUserId = getCurrentUserId(request);
        if (currentUserId == null) return unauthorized();

        boolean noText = (content == null || content.trim().isEmpty());
        boolean noFile = (mediaFile == null || mediaFile.isEmpty());
        if (noText && noFile) return fail(HttpStatus.BAD_REQUEST, "Message must have text or image");

        try {
            Conversation conv;

            if (ChatService.TYPE_BUYER_SELLER.equalsIgnoreCase(type)) {
                if (sellerId == null || sellerId < 1) return fail(HttpStatus.BAD_REQUEST, "sellerId is required");
                conv = chatService.startBuyerSellerChat(currentUserId, sellerId, null);

            } else if (ChatService.TYPE_SELLER_ADMIN.equalsIgnoreCase(type)) {
                if (adminId == null || adminId < 1) return fail(HttpStatus.BAD_REQUEST, "adminId is required");
                conv = chatService.startSellerAdminChat(currentUserId, adminId, null);

            } else {
                return fail(HttpStatus.BAD_REQUEST, "Invalid type. Use BUYER_SELLER or SELLER_ADMIN");
            }

            if (conv == null || conv.getConversationId() == null) {
                return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot create/get conversation");
            }

            String mediaUrl = null;
            Integer mediaType = null;

            if (!noFile) {
                String ct = mediaFile.getContentType();
                boolean isImage = ct != null && ct.startsWith("image/");
                boolean isVideo = ct != null && ct.startsWith("video/");
                if (!isImage && !isVideo) return fail(HttpStatus.BAD_REQUEST, "Only image/* or video/* is allowed");

                String originalName = mediaFile.getOriginalFilename();
                String ext = "";
                if (originalName != null && originalName.contains(".")) {
                    ext = originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
                }
                if (ext.isBlank()) ext = isVideo ? ".mp4" : ".jpg";

                String fileName = UUID.randomUUID() + ext;

                String uploadRoot = "C:/data/uploads/chat";  // Đảm bảo đường dẫn đúng
                Path uploadDir = Paths.get(uploadRoot);
                if (!Files.exists(uploadDir)) Files.createDirectories(uploadDir);  // Tạo thư mục nếu chưa tồn tại

                Path target = uploadDir.resolve(fileName);
                mediaFile.transferTo(target.toFile());  // Lưu file vào server

                mediaUrl = "/uploads/chat/" + fileName;  // Đường dẫn lưu trữ file
                mediaType = isVideo ? 2 : 1;  // Xác định loại media (video = 2, ảnh = 1)
            }

            Message m = chatService.sendMessage(conv.getConversationId(), currentUserId, content, mediaUrl, mediaType);
            if (m == null || m.getMessageId() == null) {
                return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot send message");
            }

            Map<String, Object> data = messageToMap(m);
            data.put("conversationId", conv.getConversationId());

            return ok(data);

        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Error sending message");
        }
    }

    // ===================== SEND (EXISTING) =====================

    @PostMapping(
            value = "/{conversationId}/send",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseBody
    public ResponseEntity<?> sendMessage(
            @PathVariable("conversationId") Integer conversationId,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "mediaFile", required = false) MultipartFile mediaFile,
            HttpServletRequest request) {

        Integer currentUserId = getCurrentUserId(request);
        if (currentUserId == null) return unauthorized();
        if (conversationId == null || conversationId < 1) return fail(HttpStatus.BAD_REQUEST, "Invalid conversationId");

        boolean noText = (content == null || content.trim().isEmpty());
        boolean noFile = (mediaFile == null || mediaFile.isEmpty());
        if (noText && noFile) return fail(HttpStatus.BAD_REQUEST, "Message must have text or image");

        try {
            String mediaUrl = null;
            Integer mediaType = null;

            if (!noFile) {
                String ct = mediaFile.getContentType();
                boolean isImage = ct != null && ct.startsWith("image/");
                boolean isVideo = ct != null && ct.startsWith("video/");
                if (!isImage && !isVideo) return fail(HttpStatus.BAD_REQUEST, "Only image/* or video/* is allowed");

                String originalName = mediaFile.getOriginalFilename();
                String ext = "";
                if (originalName != null && originalName.contains(".")) {
                    ext = originalName.substring(originalName.lastIndexOf(".")).toLowerCase();
                }
                if (ext.isBlank()) ext = isVideo ? ".mp4" : ".jpg";

                String fileName = UUID.randomUUID() + ext;

                String uploadRoot = "C:/data/uploads/chat";  // Đảm bảo đường dẫn đúng
                Path uploadDir = Paths.get(uploadRoot);
                if (!Files.exists(uploadDir)) Files.createDirectories(uploadDir);  // Tạo thư mục nếu chưa tồn tại

                Path target = uploadDir.resolve(fileName);
                mediaFile.transferTo(target.toFile());  // Lưu file vào server

                mediaUrl = "/uploads/chat/" + fileName;  // Đường dẫn lưu trữ file
                mediaType = isVideo ? 2 : 1;  // Xác định loại media (video = 2, ảnh = 1)
            }

            Message m = chatService.sendMessage(conversationId, currentUserId, content, mediaUrl, mediaType);
            if (m == null || m.getMessageId() == null) {
                return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot send message");
            }

            return ok(messageToMap(m));

        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Error sending message");
        }
    }

    // ===================== Conversation Info / Product Card =====================

    @GetMapping(value = "/{conversationId}/info", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getConversationInfo(
            @PathVariable Integer conversationId,
            HttpServletRequest request) {

        Integer userId = getCurrentUserId(request);
        if (userId == null) return unauthorized();
        if (conversationId == null || conversationId < 1) return fail(HttpStatus.BAD_REQUEST, "Invalid conversationId");

        try {
            if (!chatService.isParticipant(conversationId, userId)) {
                return fail(HttpStatus.FORBIDDEN, "Forbidden");
            }

            Conversation c = chatService.getConversationById(conversationId);
            if (c == null || c.getRelatedId() == null) return ok(null);

            Map<String, Object> product = productRepo.findProductCardById(c.getRelatedId());
            if (product == null) return ok(null);

            Map<String, Object> data = new HashMap<>();
            data.put("product", product);

            Object pid = product.get("productId");
            data.put("productUrl", (pid != null) ? ("/productdetails/" + pid) : null);

            return ok(data);

        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load conversation info");
        }
    }

    @GetMapping(value = "/{conversationId}/product-card", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getProductCard(
            @PathVariable(name = "conversationId") Integer conversationId,
            HttpServletRequest request) {

        Integer currentUserId = getCurrentUserId(request);
        if (currentUserId == null) return unauthorized();
        if (conversationId == null || conversationId < 1) return fail(HttpStatus.BAD_REQUEST, "Invalid conversationId");

        try {
            if (!chatService.isParticipant(conversationId, currentUserId)) {
                return fail(HttpStatus.FORBIDDEN, "Forbidden");
            }

            Optional<Conversation> opt = chatService.findConversationById(conversationId);
            if (opt.isEmpty()) {
                return fail(HttpStatus.NOT_FOUND, "Conversation not found");
            }

            Conversation c = opt.get();
            if (c.getRelatedId() == null) return ok(null);

            Map<String, Object> card = productRepo.findProductCardById(c.getRelatedId());
            return ok(card);

        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load product card");
        }
    }
    
    @GetMapping(value = "/conversations", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> getSidebarConversations(HttpServletRequest request) {
        Integer userId = getCurrentUserId(request);
        if (userId == null) return unauthorized();

        try {
            return ok(chatService.getSidebarConversations(userId));
        } catch (Exception e) {
            e.printStackTrace();
            return fail(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot load conversations");
        }
    }
}
