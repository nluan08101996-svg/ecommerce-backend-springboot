package projectSem4.com.dto;

public class LogoutRequest {
	private String refreshToken;
    private String deviceId;
    private Integer userId;
    
    public LogoutRequest() {}
    
	public LogoutRequest(String refreshToken, String deviceId, Integer userId) {
		super();
		this.refreshToken = refreshToken;
		this.deviceId = deviceId;
		this.userId = userId;
	}
	
	public Integer getUserId() {
		return userId;
	}

	public void setUserId(Integer userId) {
		this.userId = userId;
	}

	public String getRefreshToken() {
		return refreshToken;
	}
	public void setRefreshToken(String refreshToken) {
		this.refreshToken = refreshToken;
	}
	public String getDeviceId() {
		return deviceId;
	}
	public void setDeviceId(String deviceId) {
		this.deviceId = deviceId;
	}

	@Override
	public String toString() {
		return "LogoutRequest [refreshToken=" + refreshToken + ", deviceId=" + deviceId + ", userId=" + userId + "]";
	}
	
	    
	    
	    
		
		
		
}
