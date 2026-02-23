package projectSem4.com.dto;

import java.util.List;

public class VariantGroup {
	private String key;
	private List<String> values;

	public VariantGroup(String key, List<String> values) {
		this.key = key;
		this.values = values;
	}

	public String getKey() {
		return key;
	}

	public List<String> getValues() {
		return values;
	}
}
