package projectSem4.com.service.client;

import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CheckoutTokenService {

//    private static final String PREFIX = "checkout:token:";
//
//    @Autowired
//    private StringRedisTemplate redisTemplate;
//
//    /* ========== CREATE ========== */
//    public void create(String token, long ttlSeconds) {
//        redisTemplate.opsForValue()
//            .set(PREFIX + token, "PENDING", ttlSeconds, TimeUnit.SECONDS);
//    }
//
//    /* ========== GET STATUS ========== */
//    public String getStatus(String token) {
//        return redisTemplate.opsForValue().get(PREFIX + token);
//    }
//
//    /* ========== LOCK (PENDING → PROCESSING) ========== */
//    public boolean markProcessing(String token) {
//        String key = PREFIX + token;
//
//        // atomic: chỉ lock nếu đang PENDING
//        Boolean success = redisTemplate.opsForValue().setIfPresent(
//            key,
//            "PROCESSING"
//        );
//
//        return Boolean.TRUE.equals(success);
//    }
//
//    /* ========== COMMIT (PROCESSING → USED) ========== */
//    public void markUsed(String token) {
//        redisTemplate.opsForValue()
//            .set(PREFIX + token, "USED");
//    }
//
//    /* ========== ROLLBACK (PROCESSING → PENDING) ========== */
//    public void rollback(String token) {
//        redisTemplate.opsForValue()
//            .set(PREFIX + token, "PENDING");
//    }
}