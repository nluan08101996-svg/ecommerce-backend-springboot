package projectSem4.com.model.entities;

import java.time.LocalDateTime;

public class Conversation {

    private Integer conversationId;
    /** 
     * BUYER_SELLER: Buyer ↔ Seller
     * SELLER_ADMIN: Seller ↔ Admin
     */
    private String type;        
    /** tuỳ ý: có thể là OrderID, ShopID... hoặc null */
    private Integer relatedId;  
    private LocalDateTime createdAt;

    public Conversation() {
    }

    public Conversation(Integer conversationId, String type, Integer relatedId, LocalDateTime createdAt) {
        this.conversationId = conversationId;
        this.type = type;
        this.relatedId = relatedId;
        this.createdAt = createdAt;
    }

    public Integer getConversationId() {
        return conversationId;
    }

    public void setConversationId(Integer conversationId) {
        this.conversationId = conversationId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getRelatedId() {
        return relatedId;
    }

    public void setRelatedId(Integer relatedId) {
        this.relatedId = relatedId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "Conversation{" +
                "conversationId=" + conversationId +
                ", type='" + type + '\'' +
                ", relatedId=" + relatedId +
                ", createdAt=" + createdAt +
                '}';
    }
}
