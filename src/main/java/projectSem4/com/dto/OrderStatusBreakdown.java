package projectSem4.com.dto;

public class OrderStatusBreakdown {

	    private Long pending;
	    private Long confirmed;
	    private Long shipping;
	    private Long completed;
	    private Long cancelled;
	    private Long refunded;
		
	    public OrderStatusBreakdown() {}
	    
	    public OrderStatusBreakdown(Long pending, Long confirmed, Long shipping, Long completed, Long cancelled,
				Long refunded) {
			super();
			this.pending = pending;
			this.confirmed = confirmed;
			this.shipping = shipping;
			this.completed = completed;
			this.cancelled = cancelled;
			this.refunded = refunded;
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

		public Long getRefunded() {
			return refunded;
		}

		public void setRefunded(Long refunded) {
			this.refunded = refunded;
		}

		@Override
		public String toString() {
			return "OrderStatusBreakdown [pending=" + pending + ", confirmed=" + confirmed + ", shipping=" + shipping
					+ ", completed=" + completed + ", cancelled=" + cancelled + ", refunded=" + refunded + "]";
		}
	    
	    

}
