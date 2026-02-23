package projectSem4.com.dto;

public class ProductVariantDTO {
	public Long variantId; // ? c?n d? query sold theo VariantID
	public String variantName;
	public String sku;
	public Double price;
	public Integer quantity;

	public Integer sold; // ? NEW
}
