package projectSem4.com.dto;

import java.util.Date;
import java.util.List;

public class AuthResponse {
	private String accessToken;
    private String refreshToken;
    private Integer userId;
    private List<String> roles;
    private Date expiresAt; 

    public AuthResponse() {}

	public AuthResponse(String accessToken, String refreshToken, Integer userId, List<String> roles, Date expiresAt) {
		super();
		this.accessToken = accessToken;
		this.refreshToken = refreshToken;
		this.userId = userId;
		this.roles = roles;
		this.expiresAt = expiresAt;
	}

	public String getAccessToken() {
		return accessToken;
	}

	public void setAccessToken(String accessToken) {
		this.accessToken = accessToken;
	}

	public String getRefreshToken() {
		return refreshToken;
	}

	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}

	public Integer getUserId() {
		return userId;
	}

	public void setUserId(Integer userId) {
		this.userId = userId;
	}

	public List<String> getRoles() {
		return roles;
	}

	public void setRoles(List<String> roles) {
		this.roles = roles;
	}

	public Date getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Date expiresAt) {
		this.expiresAt = expiresAt;
	}

	@Override
	public String toString() {
		return "AuthResponse [accessToken=" + accessToken + ", refreshToken=" + refreshToken + ", userId=" + userId
				+ ", roles=" + roles + ", expiresAt=" + expiresAt + "]";
	}
    
    
    
    
}
