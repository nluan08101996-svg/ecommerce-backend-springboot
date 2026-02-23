package projectSem4.com.dto;

public class RevenueChartDTO {
	 private String label;
	    private Double value;
	    public RevenueChartDTO() {}
		public RevenueChartDTO(String label, Double value) {
			super();
			this.label = label;
			this.value = value;
		}
		public String getLabel() {
			return label;
		}
		public void setLabel(String label) {
			this.label = label;
		}
		public Double getValue() {
			return value;
		}
		public void setValue(Double value) {
			this.value = value;
		}
		@Override
		public String toString() {
			return "RevenueChartDTO [label=" + label + ", value=" + value + "]";
		}
	    
	    
}
