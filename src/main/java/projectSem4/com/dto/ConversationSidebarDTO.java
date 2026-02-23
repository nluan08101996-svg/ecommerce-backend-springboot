package projectSem4.com.dto;

import java.time.LocalDateTime;

public class ConversationSidebarDTO {
    private Integer conversationId;
    private Integer otherUserId;
    private String title;
    private String avatarUrl;
    private String lastMessagePreview;
    private LocalDateTime lastMessageAt;
    private Integer unreadCount;

    public Integer getConversationId() { return conversationId; }
    public void setConversationId(Integer conversationId) { this.conversationId = conversationId; }

    public Integer getOtherUserId() { return otherUserId; }
    public void setOtherUserId(Integer otherUserId) { this.otherUserId = otherUserId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getLastMessagePreview() { return lastMessagePreview; }
    public void setLastMessagePreview(String lastMessagePreview) { this.lastMessagePreview = lastMessagePreview; }

    public LocalDateTime getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(LocalDateTime lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public Integer getUnreadCount() { return unreadCount; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
}