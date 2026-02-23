package projectSem4.com.dto;

public class OrderStatusDTO {
	 private Long pending;      // status = 1
	    private Long confirmed;    // status = 2
	    private Long shipping;     // status = 3
	    private Long completed;    // status = 4
	    private Long cancelled;    // status = 5
	    
	    public OrderStatusDTO() {}
		public OrderStatusDTO(Long pending, Long confirmed, Long shipping, Long completed, Long cancelled) {
			super();
			this.pending = pending;
			this.confirmed = confirmed;
			this.shipping = shipping;
			this.completed = completed;
			this.cancelled = cancelled;
		}
		public Long getPending() {
			return pending;
		}
		public void setPending(Long pending) {
			this.pending = pending;
		}
		public Long getConfirmed() {
			return confirmed;
		}
		public void setConfirmed(Long confirmed) {
			this.confirmed = confirmed;
		}
		public Long getShipping() {
			return shipping;
		}
		public void setShipping(Long shipping) {
			this.shipping = shipping;
		}
		public Long getCompleted() {
			return completed;
		}
		public void setCompleted(Long completed) {
			this.completed = completed;
		}
		public Long getCancelled() {
			return cancelled;
		}
		public void setCancelled(Long cancelled) {
			this.cancelled = cancelled;
		}
		@Override
		public String toString() {
			return "OrderStatusDTO [pending=" + pending + ", confirmed=" + confirmed + ", shipping=" + shipping
					+ ", completed=" + completed + ", cancelled=" + cancelled + "]";
		}
	    
}
