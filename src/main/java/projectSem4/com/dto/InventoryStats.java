package projectSem4.com.dto;

public class InventoryStats {
    private Integer totalSkus;
    private Integer totalStock;
    private Integer lowStockCount;
    private Integer outOfStockCount;
	
    public InventoryStats() {}
    public InventoryStats(Integer totalSkus, Integer totalStock, Integer lowStockCount, Integer outOfStockCount) {
		super();
		this.totalSkus = totalSkus;
		this.totalStock = totalStock;
		this.lowStockCount = lowStockCount;
		this.outOfStockCount = outOfStockCount;
	}


	public Integer getTotalSkus() {
		return totalSkus;
	}
	public void setTotalSkus(Integer totalSkus) {
		this.totalSkus = totalSkus;
	}
	public Integer getTotalStock() {
		return totalStock;
	}
	public void setTotalStock(Integer totalStock) {
		this.totalStock = totalStock;
	}
	public Integer getLowStockCount() {
		return lowStockCount;
	}
	public void setLowStockCount(Integer lowStockCount) {
		this.lowStockCount = lowStockCount;
	}
	public Integer getOutOfStockCount() {
		return outOfStockCount;
	}
	public void setOutOfStockCount(Integer outOfStockCount) {
		this.outOfStockCount = outOfStockCount;
	}
	@Override
	public String toString() {
		return "InventoryStats [totalSkus=" + totalSkus + ", totalStock=" + totalStock + ", lowStockCount="
				+ lowStockCount + ", outOfStockCount=" + outOfStockCount + "]";
	}
    
    
}
