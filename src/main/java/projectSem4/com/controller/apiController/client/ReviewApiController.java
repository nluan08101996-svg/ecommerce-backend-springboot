package projectSem4.com.controller.apiController.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import projectSem4.com.dto.ReviewCreateRequest;
import projectSem4.com.model.entities.Review;
import projectSem4.com.model.entities.ReviewUrl;
import projectSem4.com.model.repositories.ProductVariantRepository;
import projectSem4.com.service.client.ReviewService;
import projectSem4.com.service.client.ReviewUrlService;



import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/reviews")
public class ReviewApiController {

    @Autowired
    private ReviewService reviewService;
    @Autowired
    private ReviewUrlService reviewUrlService;
    @Autowired
    private ProductVariantRepository productVariantRepo;

    @Value("${app.upload.review.dir:src/main/resources/static/uploads/reviews/}")
    private String uploadDir;

    @Value("${app.upload.review.public-prefix:/uploads/reviews/}")
    private String publicPrefix;

    /* ============================= CREATE ============================= */

    @PostMapping("/create")
    public ResponseEntity<?> create(
            @RequestBody ReviewCreateRequest payload,
            HttpServletRequest req) {

        Integer userId = (Integer) req.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("success", false, "message", "You are not logged in"));
        }

        if (payload == null || payload.getReview() == null) {
            return ResponseEntity.badRequest()
                .body(Map.of("success", false, "message", "Review data is missing"));
        }

        Review rv = payload.getReview();
        rv.setUserId(userId);

        Map<String, Object> res = reviewService.createReview(rv);
        if (!Boolean.TRUE.equals(res.get("success"))) {
            return ResponseEntity.badRequest().body(res);
        }

        Integer reviewId = (Integer) res.get("reviewId");

        // Media URLs đã upload sẵn
        List<ReviewCreateRequest.MediaItem> mediaList = payload.getMedia();
        if (mediaList != null) {
            int order = 0;
            for (ReviewCreateRequest.MediaItem mi : mediaList) {
                if (mi == null || mi.getMediaUrl() == null || mi.getMediaUrl().isBlank())
                    continue;

                order++;
                ReviewUrl m = new ReviewUrl();
                m.setReviewId(reviewId);
                m.setMediaUrl(mi.getMediaUrl());
                m.setType(mi.getType() == null ? 0 : mi.getType());
                m.setDisplayOrder(mi.getDisplayOrder() == null ? order : mi.getDisplayOrder());
                reviewUrlService.create(m);
            }
        }

        return ResponseEntity.ok(res);
    }

    /* ======================= CREATE MULTIPART ======================= */

    @PostMapping(value = "/create-multipart", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createMultipart(
            @RequestPart(name = "review") String reviewJson,
            @RequestPart(name = "files", required = false) MultipartFile[] files,
            HttpServletRequest request) {

        Integer userId = (Integer) request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("success", false, "message", "You are not logged in"));
        }

        try {
            ObjectMapper mapper = new ObjectMapper();
            ReviewCreateRequest req = mapper.readValue(reviewJson, ReviewCreateRequest.class);

            Review rv = req.getReview();
            rv.setUserId(userId);

            Map<String, Object> res = reviewService.createReview(rv);
            if (!Boolean.TRUE.equals(res.get("success"))) {
                return ResponseEntity.badRequest().body(res);
            }

            Integer reviewId = (Integer) res.get("reviewId");

            int order = 0;
            if (files != null) {
                for (MultipartFile f : files) {
                    if (f == null || f.isEmpty()) continue;
                    order++;
                    reviewUrlService.uploadAndCreate(reviewId, f, order);
                }
            }

            return ResponseEntity.ok(res);

        } catch (Exception e) {
            return ResponseEntity.status(500)
            		.body(Map.of("success", false, "message", "Error creating review"));
        }
    }

    /* ============================= MEDIA UPLOAD ============================= */

    @PostMapping(value = "/media/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadMedia(@RequestParam(name = "file") MultipartFile file) {

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "File trống"));
        }

        try {
            Files.createDirectories(Path.of(uploadDir));
            String url = saveFileAndReturnPublicUrl(file);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "url", url,
                    "type", isVideoContentType(file.getContentType()) ? 1 : 0
            ));
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(Map.of("success", false, "message", "Upload failed"));
        }
    }

    /* ============================= UPDATE / DELETE ============================= */

    @PutMapping
    public ResponseEntity<?> update(@RequestBody Review payload, HttpServletRequest req) {

        Integer userId = (Integer) req.getAttribute("userId");
        if (userId == null)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        payload.setUserId(userId);
        Map<String, Object> res = reviewService.updateReview(payload);
        return Boolean.TRUE.equals(res.get("success"))
                ? ResponseEntity.ok(res)
                : ResponseEntity.badRequest().body(res);
    }

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<?> delete(@PathVariable(name = "reviewId") Integer reviewId, HttpServletRequest req) {

        Integer userId = (Integer) req.getAttribute("userId");
        if (userId == null)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        Map<String, Object> res = reviewService.deleteReview(reviewId);
        return Boolean.TRUE.equals(res.get("success"))
                ? ResponseEntity.ok(res)
                : ResponseEntity.badRequest().body(res);
    }

    /* ============================= QUERY ============================= */

    @GetMapping("/{reviewId}")
    public ResponseEntity<?> detail(@PathVariable int reviewId) {
        Review r = reviewService.getById(reviewId);
        return r != null
                ? ResponseEntity.ok(Map.of("success", true, "data", r))
                : ResponseEntity.status(404)
                .body(Map.of("success", false, "message", "Review not found"));
    }

    @GetMapping
    public ResponseEntity<?> getByProduct(
            @RequestParam(name = "productId") Integer productId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return ResponseEntity.ok(reviewService.getByProduct(productId, page, size));
    }

    @GetMapping("/exists")
    public ResponseEntity<?> exists(
            @RequestParam String orderId,
            HttpServletRequest req) {

        Integer userId = (Integer) req.getAttribute("userId");
        if (userId == null)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        boolean ok = reviewService.existsUserReviewForOrder(userId, orderId);
        return ResponseEntity.ok(Map.of("success", true, "exists", ok));
    }

    /* ============================= MEDIA CRUD ============================= */

    @GetMapping("/media")
    public ResponseEntity<?> mediaByReview(
            @RequestParam(name="reviewId") int reviewId,
            @RequestParam(name="type", required = false) Integer type,
            @RequestParam(name="page", defaultValue = "1") int page,
            @RequestParam(name="size",defaultValue = "20") int size) {

        return ResponseEntity.ok(
                reviewUrlService.getByReviewPaged(reviewId, type, page, size)
        );
    }

    @DeleteMapping("/media/{mediaId}")
    public ResponseEntity<?> mediaDelete(@PathVariable Integer mediaId, HttpSession session) {

        Integer userId = (Integer) session.getAttribute("userId");
        if (userId == null)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        var res = reviewUrlService.delete(mediaId);
        return Boolean.TRUE.equals(res.get("success"))
                ? ResponseEntity.ok(res)
                : ResponseEntity.badRequest().body(res);
    }

    /* ============================= UTIL ============================= */

    private boolean isVideoContentType(String contentType) {
        return contentType != null && contentType.toLowerCase().startsWith("video");
    }

    private String saveFileAndReturnPublicUrl(MultipartFile file) throws IOException {
        String original = StringUtils.cleanPath(file.getOriginalFilename());
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.'))
                : "";
        String fileName = UUID.randomUUID().toString().replace("-", "") + ext;

        Path abs = Path.of(uploadDir, fileName);
        Files.copy(file.getInputStream(), abs, StandardCopyOption.REPLACE_EXISTING);
        return publicPrefix + fileName;
    }
}