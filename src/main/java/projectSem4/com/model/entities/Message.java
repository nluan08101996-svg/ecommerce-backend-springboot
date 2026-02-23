package projectSem4.com.model.entities;

import java.time.LocalDateTime;

public class Message {

	private Integer messageId;
	private Integer conversationId;
	private Integer senderId;
	private String content;
	private LocalDateTime createdAt;
	private Boolean isRead;
	private String mediaUrl;
	private Integer mediaType;

	public Message() {
	}

	public Message(Integer messageId, Integer conversationId, Integer senderId, String content, LocalDateTime createdAt,
			Boolean isRead, String mediaUrl, Integer mediaType) {
		this.messageId = messageId;
		this.conversationId = conversationId;
		this.senderId = senderId;
		this.content = content;
		this.createdAt = createdAt;
		this.isRead = isRead;
		this.mediaUrl = mediaUrl;
		this.mediaType = mediaType;
	}

	public Integer getMessageId() {
		return messageId;
	}

	public void setMessageId(Integer messageId) {
		this.messageId = messageId;
	}

	public Integer getConversationId() {
		return conversationId;
	}

	public void setConversationId(Integer conversationId) {
		this.conversationId = conversationId;
	}

	public Integer getSenderId() {
		return senderId;
	}

	public void setSenderId(Integer senderId) {
		this.senderId = senderId;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public Boolean getIsRead() {
		return isRead;
	}

	public void setIsRead(Boolean isRead) {
		this.isRead = isRead;
	}

	public String getMediaUrl() {
		return mediaUrl;
	}

	public void setMediaUrl(String mediaUrl) {
		this.mediaUrl = mediaUrl;
	}

	public Integer getMediaType() {
		return mediaType;
	}

	public void setMediaType(Integer mediaType) {
		this.mediaType = mediaType;
	}

	@Override
	public String toString() {
	    return "Message{" +
	            "messageId=" + messageId +
	            ", conversationId=" + conversationId +
	            ", senderId=" + senderId +
	            ", content='" + content + '\'' +
	            ", createdAt=" + createdAt +
	            ", isRead=" + isRead +
	            ", mediaUrl='" + mediaUrl + '\'' +
	            ", mediaType=" + mediaType +
	            '}';
	}

}
