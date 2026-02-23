package projectSem4.com.service.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import projectSem4.com.model.entities.NotificationTemplate;
import projectSem4.com.model.repositories.NotificationTemplateRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationTemplateService {

	@Autowired
	private NotificationTemplateRepository templateRepo;

	// =============== CONFIG VALIDATION (tùy DB bạn chỉnh lại max) ===============
	private static final int CODE_MIN = 3;
	private static final int CODE_MAX = 50;
	private static final int TITLE_MAX = 120;
	private static final int CONTENT_MAX = 2000;
	private static final int URL_MAX = 255;

	// =============== HELPERS ===============
	private static boolean isBlank(String s) {
		return s == null || s.trim().isEmpty();
	}

	private static String norm(String s) {
		return s == null ? null : s.trim();
	}

	/**
	 * Chuẩn hóa code: - trim - uppercase - space -> underscore
	 */
	private static String normCode(String code) {
		if (code == null)
			return null;
		String c = code.trim().toUpperCase();
		c = c.replaceAll("\\s+", "_");
		return c;
	}

	private static boolean isValidType(Integer type) {
		return type == null || (type >= 0 && type <= 3);
	}

	private static boolean isValidRedirectUrl(String url) {
		if (url == null || url.isEmpty())
			return true; // optional
		// rule mềm: chỉ cho URL nội bộ dạng /...
		return url.startsWith("/");
	}

	// =============== VALIDATION CORE ===============
	/**
	 * Validate theo "business + DB safety". excludeId: dùng cho update (check
	 * unique code trừ chính nó)
	 */
	private Map<String, Object> validateTemplate(NotificationTemplate tpl, Integer excludeId) {
		Map<String, Object> res = new HashMap<>();

		if (tpl == null) {
			res.put("ok", false);
			res.put("message", "Thiếu dữ liệu template.");
			return res;
		}

		// normalize fields
		tpl.setCode(normCode(tpl.getCode()));
		tpl.setTitle(norm(tpl.getTitle()));
		tpl.setContent(norm(tpl.getContent()));
		tpl.setRedirectUrl(norm(tpl.getRedirectUrl()));

		// code required
		if (isBlank(tpl.getCode())) {
			res.put("ok", false);
			res.put("message", "Vui lòng nhập mã code (Code).");
			return res;
		}

		// code length + format
		if (tpl.getCode().length() < CODE_MIN || tpl.getCode().length() > CODE_MAX) {
			res.put("ok", false);
			res.put("message", "Code phải dài " + CODE_MIN + "–" + CODE_MAX + " ký tự.");
			return res;
		}

		if (!tpl.getCode().matches("^[A-Z0-9_]+$")) {
			res.put("ok", false);
			res.put("message", "Code chỉ được chứa A-Z, 0-9 và dấu gạch dưới (_).");
			return res;
		}

		// content required
		if (isBlank(tpl.getContent())) {
			res.put("ok", false);
			res.put("message", "Vui lòng nhập nội dung (Content).");
			return res;
		}

		// content length
		if (tpl.getContent().length() > CONTENT_MAX) {
			res.put("ok", false);
			res.put("message", "Nội dung quá dài (tối đa " + CONTENT_MAX + " ký tự).");
			return res;
		}

		// title optional but length
		if (tpl.getTitle() != null && tpl.getTitle().length() > TITLE_MAX) {
			res.put("ok", false);
			res.put("message", "Tiêu đề quá dài (tối đa " + TITLE_MAX + " ký tự).");
			return res;
		}

		// redirectUrl optional but validate + length
		if (tpl.getRedirectUrl() != null && tpl.getRedirectUrl().length() > URL_MAX) {
			res.put("ok", false);
			res.put("message", "Link điều hướng quá dài (tối đa " + URL_MAX + " ký tự).");
			return res;
		}

		if (!isValidRedirectUrl(tpl.getRedirectUrl())) {
			res.put("ok", false);
			res.put("message", "Link điều hướng không hợp lệ. Nên bắt đầu bằng '/'.");
			return res;
		}

		// type optional but if provided must be 0..3
		if (!isValidType(tpl.getType())) {
			res.put("ok", false);
			res.put("message", "Loại (Type) không hợp lệ.");
			return res;
		}

		// unique code check
		boolean codeExists;
		if (excludeId == null) {
			codeExists = templateRepo.existsByCode(tpl.getCode());
		} else {
			codeExists = templateRepo.existsByCodeExceptId(tpl.getCode(), excludeId);
		}

		if (codeExists) {
			res.put("ok", false);
			res.put("message", "Code đã tồn tại. Vui lòng dùng code khác.");
			return res;
		}

		res.put("ok", true);
		return res;
	}

	// ================== CREATE ==================
	public Map<String, Object> createTemplateJson(NotificationTemplate tpl) {
		Map<String, Object> res = new HashMap<>();
		try {
			Map<String, Object> v = validateTemplate(tpl, null);
			if (!(v.get("ok") instanceof Boolean) || !((Boolean) v.get("ok"))) {
				return v;
			}

			// đảm bảo active không null
			if (tpl.getActive() == null)
				tpl.setActive(false);

			Integer id = templateRepo.createReturningId(tpl);
			if (id == null || id <= 0) {
				res.put("ok", false);
				res.put("message", "Không tạo được template.");
			} else {
				res.put("ok", true);
				res.put("templateId", id);
				res.put("message", "Tạo template thành công!");
			}
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Lỗi khi tạo template: " + e.getMessage());
			return res;
		}
	}

	public boolean createTemplate(NotificationTemplate tpl) {
		Object ok = createTemplateJson(tpl).get("ok");
		return ok instanceof Boolean && (Boolean) ok;
	}

	// ================== READ ==================
	public NotificationTemplate findById(Integer id) {
		return (id == null) ? null : templateRepo.findById(id);
	}

	public List<NotificationTemplate> findAll() {
		return templateRepo.findAll();
	}

	/** page là 1-based giống controller */
	public List<NotificationTemplate> findAllPaged(int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);
		return templateRepo.findAllPaged(p, s);
	}

	// ================== FILTER + PAGINATION ==================
	/**
	 * keyword: tìm trong code/title/content/redirectUrl (tùy repo) type: 0..3 hoặc
	 * null active: true/false hoặc null month: 1..12 hoặc null (lọc theo createdAt)
	 * - nếu DB chưa có createdAt thì repo có thể ignore.
	 */
	public List<NotificationTemplate> searchTemplates(String keyword, Integer type, Boolean active, Integer month,
			int page, int size) {
		int p = Math.max(1, page);
		int s = Math.max(1, size);

		String kw = norm(keyword);
		if (kw != null && kw.isBlank())
			kw = null;

		// sanitize type/month (không hợp lệ thì bỏ)
		if (type != null && (type < 0 || type > 3))
			type = null;
		if (month != null && (month < 1 || month > 12))
			month = null;

		return templateRepo.searchTemplates(kw, type, active, month, p, s);
	}

	public int countTemplates(String keyword, Integer type, Boolean active, Integer month) {
		String kw = norm(keyword);
		if (kw != null && kw.isBlank())
			kw = null;

		if (type != null && (type < 0 || type > 3))
			type = null;
		if (month != null && (month < 1 || month > 12))
			month = null;

		Integer c = templateRepo.countTemplates(kw, type, active, month);
		return (c == null) ? 0 : c;
	}

	// ================== UPDATE ==================
	public Map<String, Object> updateTemplateJson(NotificationTemplate tpl) {
		Map<String, Object> res = new HashMap<>();
		try {
			if (tpl == null || tpl.getTemplateId() == null) {
				res.put("ok", false);
				res.put("message", "Thiếu TemplateID.");
				return res;
			}

			Map<String, Object> v = validateTemplate(tpl, tpl.getTemplateId());
			if (!(v.get("ok") instanceof Boolean) || !((Boolean) v.get("ok"))) {
				return v;
			}

			if (tpl.getActive() == null)
				tpl.setActive(false);

			boolean ok = templateRepo.updateTemplateBoolean(tpl);
			res.put("ok", ok);
			res.put("message", ok ? "Cập nhật template thành công!" : "Cập nhật template thất bại!");
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Lỗi cập nhật template: " + e.getMessage());
			return res;
		}
	}

	// ================== DELETE ==================
	public Map<String, Object> deleteByIdJson(Integer id) {
		Map<String, Object> res = new HashMap<>();
		try {
			if (id == null) {
				res.put("ok", false);
				res.put("message", "Thiếu TemplateID.");
				return res;
			}

			boolean ok = templateRepo.deleteByIdBoolean(id);
			res.put("ok", ok);
			res.put("message", ok ? "Xóa template thành công!" : "Xóa template thất bại!");
			return res;

		} catch (Exception e) {
			res.put("ok", false);
			res.put("message", "Lỗi khi xóa template: " + e.getMessage());
			return res;
		}
	}
}
