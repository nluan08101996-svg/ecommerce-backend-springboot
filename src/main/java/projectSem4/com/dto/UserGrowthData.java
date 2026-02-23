package projectSem4.com.dto;

public class UserGrowthData {
    private String period;
    private Long newUsers;
    private Long activeUsers;
    private Long totalUsers;
    
    public UserGrowthData() {}
	public UserGrowthData(String period, Long newUsers, Long activeUsers, Long totalUsers) {
		super();
		this.period = period;
		this.newUsers = newUsers;
		this.activeUsers = activeUsers;
		this.totalUsers = totalUsers;
	}
	public String getPeriod() {
		return period;
	}
	public void setPeriod(String period) {
		this.period = period;
	}
	public Long getNewUsers() {
		return newUsers;
	}
	public void setNewUsers(Long newUsers) {
		this.newUsers = newUsers;
	}
	public Long getActiveUsers() {
		return activeUsers;
	}
	public void setActiveUsers(Long activeUsers) {
		this.activeUsers = activeUsers;
	}
	public Long getTotalUsers() {
		return totalUsers;
	}
	public void setTotalUsers(Long totalUsers) {
		this.totalUsers = totalUsers;
	}
	@Override
	public String toString() {
		return "UserGrowthData [period=" + period + ", newUsers=" + newUsers + ", activeUsers=" + activeUsers
				+ ", totalUsers=" + totalUsers + "]";
	}
    
    
    
}
