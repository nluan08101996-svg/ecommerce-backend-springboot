package projectSem4.com.model.entities;

public class ConversationParticipant {

    private Integer id;
    private Integer conversationId;
    private Integer userId;
    /** BUYER, SELLER, ADMIN */
    private String role; 

    public ConversationParticipant() {
    }

    public ConversationParticipant(Integer id, Integer conversationId, Integer userId, String role) {
        this.id = id;
        this.conversationId = conversationId;
        this.userId = userId;
        this.role = role;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getConversationId() {
        return conversationId;
    }

    public void setConversationId(Integer conversationId) {
        this.conversationId = conversationId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    @Override
    public String toString() {
        return "ConversationParticipant{" +
                "id=" + id +
                ", conversationId=" + conversationId +
                ", userId=" + userId +
                ", role='" + role + '\'' +
                '}';
    }
}
