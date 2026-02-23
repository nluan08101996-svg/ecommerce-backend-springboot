package projectSem4.com.service;

import org.springframework.stereotype.Service;

import projectSem4.com.dto.ConversationSidebarDTO;
import projectSem4.com.model.entities.Conversation;
import projectSem4.com.model.entities.ConversationParticipant;
import projectSem4.com.model.entities.Message;
import projectSem4.com.model.entities.User;
import projectSem4.com.model.repositories.ConversationParticipantRepository;
import projectSem4.com.model.repositories.ConversationRepository;
import projectSem4.com.model.repositories.MessageRepository;
import projectSem4.com.model.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ChatService {

    public static final String TYPE_BUYER_SELLER = "BUYER_SELLER";
    public static final String TYPE_SELLER_ADMIN = "SELLER_ADMIN";

    private final ConversationRepository conversationRepo;
    private final ConversationParticipantRepository participantRepo;
    private final MessageRepository messageRepo;
    private final UserRepository userRepo;

    public ChatService(ConversationRepository conversationRepo,
                       ConversationParticipantRepository participantRepo,
                       MessageRepository messageRepo, UserRepository userRepo) {
        this.conversationRepo = conversationRepo;
        this.participantRepo = participantRepo;
        this.messageRepo = messageRepo;
        this.userRepo = userRepo;
    }

    /* ================== Core helper ================== */

    private Conversation getOrCreateConversationInternal(Integer userAId, Integer userBId, Integer relatedId,
                                                         String type, String roleA, String roleB) {
        if (userAId == null || userBId == null) {
            throw new IllegalArgumentException("User IDs must not be null");
        }

        try {
        	Optional<Conversation> existing =
        		    conversationRepo.findByParticipantsTypeAndRelatedId(userAId, userBId, type, relatedId);
            if (existing.isPresent()) return existing.get();

            Conversation c = new Conversation();
            c.setType(type);
            c.setRelatedId(relatedId);
            c.setCreatedAt(LocalDateTime.now());
            c = conversationRepo.insert(c);

            ConversationParticipant pa = new ConversationParticipant();
            pa.setConversationId(c.getConversationId());
            pa.setUserId(userAId);
            pa.setRole(roleA);
            participantRepo.insert(pa);

            ConversationParticipant pb = new ConversationParticipant();
            pb.setConversationId(c.getConversationId());
            pb.setUserId(userBId);
            pb.setRole(roleB);
            participantRepo.insert(pb);

            return c;

        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getOrCreateConversationInternal error: " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }

    /* ================== 1. Buyer ↔ Seller ================== */

    public Conversation startBuyerSellerChat(Integer buyerId, Integer sellerId, Integer relatedId) {
        return getOrCreateConversationInternal(buyerId, sellerId, relatedId, TYPE_BUYER_SELLER, "BUYER", "SELLER");
    }

    /* ================== 2. Seller ↔ Admin ================== */

    public Conversation startSellerAdminChat(Integer sellerId, Integer adminId, Integer relatedId) {
        return getOrCreateConversationInternal(sellerId, adminId, relatedId, TYPE_SELLER_ADMIN, "SELLER", "ADMIN");
    }

    /* ================== 3. Gửi tin nhắn ================== */

    public Message sendMessage(Integer conversationId,
                               Integer senderId,
                               String content,
                               String mediaUrl,
                               Integer mediaType) {

        if (conversationId == null || senderId == null) {
            throw new IllegalArgumentException("conversationId & senderId must not be null");
        }

        boolean noText = (content == null || content.isBlank());
        boolean noMedia = (mediaUrl == null || mediaUrl.isBlank());
        if (noText && noMedia) {
            throw new IllegalArgumentException("Message must have text or media");
        }

        try {
            boolean isParticipant = participantRepo.existsByConversationIdAndUserId(conversationId, senderId);
            if (!isParticipant) {
                System.err.println("⚠ [ChatService] User " + senderId +
                        " is not participant of conversation " + conversationId);
                return null;
            }

            Message m = new Message();
            m.setConversationId(conversationId);
            m.setSenderId(senderId);

            m.setContent(noText ? null : content.trim());
            m.setMediaUrl(noMedia ? null : mediaUrl);
            m.setMediaType(noMedia ? null : mediaType);

            m.setCreatedAt(LocalDateTime.now());
            m.setIsRead(false);

            return messageRepo.insert(m);

        } catch (Exception ex) {
            System.err.println("❌ [ChatService] sendMessage error: " + ex.getMessage());
            ex.printStackTrace();
            return null;
        }
    }

    /* ================== 4. Lấy tin nhắn ================== */

    public List<Message> getMessages(Integer conversationId, Integer currentUserId) {
        if (conversationId == null) return Collections.emptyList();

        try {
            if (currentUserId != null) {
                boolean isParticipant = participantRepo.existsByConversationIdAndUserId(conversationId, currentUserId);
                if (!isParticipant) return Collections.emptyList();
            }

            List<Message> list = messageRepo.findByConversationId(conversationId);

            if (currentUserId != null) {
                messageRepo.markAsReadForUser(conversationId, currentUserId);
            }

            return list;

        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getMessages error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public List<Message> getNewMessages(Integer conversationId, LocalDateTime afterTime, Integer currentUserId) {
        if (conversationId == null || afterTime == null) return Collections.emptyList();

        try {
            if (currentUserId != null) {
                boolean isParticipant = participantRepo.existsByConversationIdAndUserId(conversationId, currentUserId);
                if (!isParticipant) return Collections.emptyList();
            }

            List<Message> list = messageRepo.findByConversationIdAndAfterTime(conversationId, afterTime);

            if (currentUserId != null) {
                messageRepo.markAsReadForUser(conversationId, currentUserId);
            }

            return list;

        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getNewMessages error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    /* ================== 5. Lấy danh sách cuộc trò chuyện ================== */

    public List<Conversation> getAllConversationsForUser(Integer userId) {
        if (userId == null) return Collections.emptyList();
        try {
            return conversationRepo.findAllByUserId(userId);
        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getAllConversationsForUser error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public List<Conversation> getBuyerSellerConversations(Integer userId) {
        if (userId == null) return Collections.emptyList();
        try {
            return conversationRepo.findAllByUserIdAndType(userId, TYPE_BUYER_SELLER);
        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getBuyerSellerConversations error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }

    public List<Conversation> getSellerAdminConversations(Integer userId) {
        if (userId == null) return Collections.emptyList();
        try {
            return conversationRepo.findAllByUserIdAndType(userId, TYPE_SELLER_ADMIN);
        } catch (Exception ex) {
            System.err.println("❌ [ChatService] getSellerAdminConversations error: " + ex.getMessage());
            ex.printStackTrace();
            return Collections.emptyList();
        }
    }
    
    public Conversation getConversationById(Integer id) {
        return conversationRepo.findById(id).orElse(null);
    }
    
    public Optional<Conversation> findConversationById(Integer conversationId) {
        return conversationRepo.findById(conversationId);
    }
    
    public boolean isParticipant(Integer conversationId, Integer userId) {
        return participantRepo.existsByConversationIdAndUserId(conversationId, userId);
    }
    
    public Integer getOtherUserId(Conversation conversation, Integer userId) {
        List<ConversationParticipant> participants = participantRepo.findByConversationId(conversation.getConversationId());
        for (ConversationParticipant participant : participants) {
            // Nếu userId không phải là ID của người tham gia này, trả về ID của người tham gia còn lại
            if (!participant.getUserId().equals(userId)) {
                return participant.getUserId();
            }
        }
        return null;  // Trả về null nếu không tìm thấy người dùng khác
    }

    public List<ConversationSidebarDTO> getSidebarConversations(Integer userId) {
        // Lấy danh sách các cuộc trò chuyện của người dùng dưới dạng ConversationSidebarDTO
        List<ConversationSidebarDTO> sidebarConversations = conversationRepo.findSidebarByUserId(userId);

        // Nếu không có cuộc trò chuyện nào thì trả về danh sách trống
        if (sidebarConversations.isEmpty()) {
            return sidebarConversations;
        }

        // Lấy tất cả ID người dùng liên quan trong một lần truy vấn
        List<Integer> otherUserIds = new ArrayList<>();
        for (ConversationSidebarDTO sidebarDTO : sidebarConversations) {
            Integer otherUserId = sidebarDTO.getOtherUserId(); // Lấy ID người dùng khác từ DTO
            if (otherUserId != null) {
                otherUserIds.add(otherUserId);
            }
        }

        // Nếu không có người dùng nào thì trả về danh sách trống
        if (otherUserIds.isEmpty()) {
            return sidebarConversations;
        }

        // Lấy tất cả người dùng liên quan một lần thay vì nhiều lần
        Map<Integer, User> usersMap = new HashMap<>();
        List<User> users = userRepo.findAllById(otherUserIds);  // Truy vấn tất cả người dùng liên quan một lần
        for (User user : users) {
            usersMap.put(user.getUserId(), user);
        }

        // Lấy tin nhắn cuối cùng cho tất cả các cuộc trò chuyện một lần
        Map<Integer, Message> lastMessagesMap = new HashMap<>();
        for (ConversationSidebarDTO sidebarDTO : sidebarConversations) {
            Integer conversationId = sidebarDTO.getConversationId();
            Message lastMessage = messageRepo.findLastMessageForConversation(conversationId).orElse(null);
            if (lastMessage != null) {
                lastMessagesMap.put(conversationId, lastMessage);
            }
        }

        // Duyệt qua danh sách cuộc trò chuyện và ánh xạ các thông tin cần thiết vào ConversationSidebarDTO
        for (ConversationSidebarDTO sidebarDTO : sidebarConversations) {
            Integer otherUserId = sidebarDTO.getOtherUserId();

            // Lấy thông tin người dùng khác từ map
            User otherUser = usersMap.get(otherUserId);
            if (otherUser != null) {
                sidebarDTO.setTitle(otherUser.getFullName());
                sidebarDTO.setAvatarUrl(otherUser.getImage());
            }

            // Lấy thông tin tin nhắn cuối cùng từ lastMessagesMap
            Message lastMessage = lastMessagesMap.get(sidebarDTO.getConversationId());
            if (lastMessage != null) {
                sidebarDTO.setLastMessagePreview(lastMessage.getContent());
                sidebarDTO.setLastMessageAt(lastMessage.getCreatedAt());
            }

            // Đếm số tin nhắn chưa đọc
            Integer unreadCount = messageRepo.countUnreadMessages(sidebarDTO.getConversationId(), userId);
            sidebarDTO.setUnreadCount(unreadCount);
        }

        return sidebarConversations;  // Trả về danh sách các ConversationSidebarDTO
    }
    
    public Integer findDefaultAdminId() {
        return userRepo.findAnyAdminId(); // Option A
        // hoặc: return userRepository.findAnyAdminIdByRoleId(ADMIN_ROLE_ID); // Option B
    }
}
