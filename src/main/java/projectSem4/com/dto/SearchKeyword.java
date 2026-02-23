package projectSem4.com.dto;

import java.math.BigDecimal;

public class SearchKeyword {
    private String keyword;
    private Integer searchCount;
    private BigDecimal totalRevenue;
    private Double conversionRate;
    
    
    public SearchKeyword() {}
    public SearchKeyword(String keyword, Integer searchCount, BigDecimal totalRevenue, Double conversionRate) {
		super();
		this.keyword = keyword;
		this.searchCount = searchCount;
		this.totalRevenue = totalRevenue;
		this.conversionRate = conversionRate;
	}
    
    
	public String getKeyword() {
		return keyword;
	}
	public void setKeyword(String keyword) {
		this.keyword = keyword;
	}
	public Integer getSearchCount() {
		return searchCount;
	}
	public void setSearchCount(Integer searchCount) {
		this.searchCount = searchCount;
	}
	public BigDecimal getTotalRevenue() {
		return totalRevenue;
	}
	public void setTotalRevenue(BigDecimal totalRevenue) {
		this.totalRevenue = totalRevenue;
	}
	public Double getConversionRate() {
		return conversionRate;
	}
	public void setConversionRate(Double conversionRate) {
		this.conversionRate = conversionRate;
	}
	@Override
	public String toString() {
		return "SearchKeyword [keyword=" + keyword + ", searchCount=" + searchCount + ", totalRevenue=" + totalRevenue
				+ ", conversionRate=" + conversionRate + "]";
	}
    
    
}
