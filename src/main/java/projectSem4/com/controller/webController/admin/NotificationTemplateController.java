package projectSem4.com.controller.webController.admin;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import projectSem4.com.dto.NotificationTemplateForm;
import projectSem4.com.model.entities.NotificationTemplate;
import projectSem4.com.service.admin.NotificationTemplateService;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/notification-templates")
public class NotificationTemplateController {

	@Autowired
	private NotificationTemplateService templateService;

	/* ================== PAGE LIST (FILTER + PAGINATION) ================== */
	@GetMapping({ "", "/" })
	public String index(@RequestParam(value = "page", defaultValue = "1") int page,
			@RequestParam(value = "size", defaultValue = "10") int size,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "type", required = false) String typeStr,
			@RequestParam(value = "active", required = false) String activeStr,
			@RequestParam(value = "month", required = false) String monthStr, Model model) {

		int currentPage = Math.max(1, page);
		int pageSize = Math.max(1, size);

		// ===== parse type =====
		Integer type = null;
		if (typeStr != null && !typeStr.isBlank()) {
			try {
				type = Integer.parseInt(typeStr.trim());
			} catch (Exception ignored) {
				type = null;
			}
		}

		// ===== parse active =====
		Boolean active = null;
		if (activeStr != null && !activeStr.isBlank()) {
			String v = activeStr.trim();
			if ("1".equals(v) || "true".equalsIgnoreCase(v))
				active = true;
			else if ("0".equals(v) || "false".equalsIgnoreCase(v))
				active = false;
		}

		// ===== parse month (yyyy-MM) -> monthValue =====
		Integer month = null; // 1..12
		if (monthStr != null && !monthStr.isBlank()) {
			try {
				month = YearMonth.parse(monthStr.trim()).getMonthValue();
			} catch (Exception ignored) {
				month = null;
			}
		}

		// ===== query =====
		List<NotificationTemplate> templates = templateService.searchTemplates(keyword, type, active, month,
				currentPage, pageSize);

		int totalItems = templateService.countTemplates(keyword, type, active, month);

		int totalPages = (int) Math.ceil(totalItems / (double) pageSize);
		if (totalPages <= 0)
			totalPages = 1;

		// ===== model for view =====
		model.addAttribute("templates", templates);

		model.addAttribute("keyword", keyword);
		model.addAttribute("type", typeStr);
		model.addAttribute("active", activeStr);
		model.addAttribute("month", monthStr);
		model.addAttribute("size", pageSize);

		model.addAttribute("currentPage", currentPage);
		model.addAttribute("totalPages", totalPages);

		return "admin/notificationTemplates/index";
	}

	/* ================== CREATE PAGE ================== */
	@GetMapping("/create")
	public String createPage(Model model) {
		if (!model.containsAttribute("form")) {
			model.addAttribute("form", new NotificationTemplateForm());
		}
		return "admin/notificationTemplates/create";
	}

	@PostMapping("/create")
	public String createSubmit(@ModelAttribute("form") NotificationTemplateForm form, BindingResult binding,
			Model model) {

		// ===== VALIDATE (tối thiểu ở controller) =====
		if (form.getCode() == null || form.getCode().isBlank()) {
			binding.rejectValue("code", "required", "Vui lòng nhập code");
		}
		if (form.getContent() == null || form.getContent().isBlank()) {
			binding.rejectValue("content", "required", "Vui lòng nhập nội dung");
		}

		if (binding.hasErrors()) {
			return "admin/notificationTemplates/create";
		}

		// ===== MAP FORM → ENTITY =====
		NotificationTemplate tpl = new NotificationTemplate();
		tpl.setCode(form.getCode().trim());
		tpl.setTitle(form.getTitle());
		tpl.setContent(form.getContent());
		tpl.setRedirectUrl(form.getRedirectUrl());
		tpl.setType(form.getType());
		tpl.setActive(Boolean.TRUE.equals(form.getActive()));

		// ===== SAVE =====
		boolean ok = templateService.createTemplate(tpl);
		model.addAttribute("ok", ok);
		model.addAttribute("message", ok ? "Tạo template thành công!" : "Tạo template thất bại!");

		if (ok)
			model.addAttribute("form", new NotificationTemplateForm());

		return "admin/notificationTemplates/create";
	}

	/* ================== EDIT PAGE ================== */
	@GetMapping("/{id}/edit")
	public String editPage(@PathVariable("id") Integer id, Model model, RedirectAttributes ra) {

		NotificationTemplate tpl = templateService.findById(id);
		if (tpl == null) {
			ra.addFlashAttribute("ok", false);
			ra.addFlashAttribute("message", "Template không tồn tại.");
			return "redirect:/admin/notification-templates";
		}

		// Nếu view dùng th:object="${form}" => map entity -> form
		NotificationTemplateForm form = new NotificationTemplateForm();
		form.setCode(tpl.getCode());
		form.setTitle(tpl.getTitle());
		form.setContent(tpl.getContent());
		form.setRedirectUrl(tpl.getRedirectUrl());
		form.setType(tpl.getType());
		form.setActive(Boolean.TRUE.equals(tpl.getActive()));

		model.addAttribute("templateId", tpl.getTemplateId());
		model.addAttribute("form", form);

		return "admin/notificationTemplates/edit";
	}

	@PostMapping("/{id}/edit")
	public String editSubmit(@PathVariable("id") Integer id, @ModelAttribute("form") NotificationTemplateForm form,
			BindingResult binding, Model model, RedirectAttributes ra) {

		// ===== VALIDATE (tối thiểu ở controller) =====
		if (form.getCode() == null || form.getCode().isBlank()) {
			binding.rejectValue("code", "required", "Vui lòng nhập code");
		}
		if (form.getContent() == null || form.getContent().isBlank()) {
			binding.rejectValue("content", "required", "Vui lòng nhập nội dung");
		}

		if (binding.hasErrors()) {
			model.addAttribute("templateId", id);
			return "admin/notificationTemplates/edit";
		}

		// ===== MAP FORM → ENTITY =====
		NotificationTemplate tpl = new NotificationTemplate();
		tpl.setTemplateId(id);
		tpl.setCode(form.getCode().trim());
		tpl.setTitle(form.getTitle());
		tpl.setContent(form.getContent());
		tpl.setRedirectUrl(form.getRedirectUrl());
		tpl.setType(form.getType());
		tpl.setActive(Boolean.TRUE.equals(form.getActive()));

		// ===== UPDATE =====
		Map<String, Object> res = templateService.updateTemplateJson(tpl);
		boolean ok = (res.get("ok") instanceof Boolean) && (Boolean) res.get("ok");
		String message = (res.get("message") != null) ? String.valueOf(res.get("message"))
				: (ok ? "Cập nhật thành công!" : "Cập nhật thất bại!");

		if (ok) {
			// về list và show message giống listProduct pattern
			ra.addFlashAttribute("ok", true);
			ra.addFlashAttribute("message", message);
			return "redirect:/admin/notification-templates";
		}

		// ở lại trang edit để show lỗi
		model.addAttribute("ok", false);
		model.addAttribute("message", message);
		model.addAttribute("templateId", id);
		return "admin/notificationTemplates/edit";
	}

	/* ================== DELETE ================== */
	@PostMapping("/{id}/delete")
	public String delete(@PathVariable("id") Integer id, RedirectAttributes ra) {
		Map<String, Object> res = templateService.deleteByIdJson(id);

		boolean ok = (res.get("ok") instanceof Boolean) && (Boolean) res.get("ok");
		String message = (res.get("message") != null) ? String.valueOf(res.get("message"))
				: (ok ? "Xóa thành công!" : "Xóa thất bại!");

		ra.addFlashAttribute("ok", ok);
		ra.addFlashAttribute("message", message);

		return "redirect:/admin/notification-templates";
	}
}
