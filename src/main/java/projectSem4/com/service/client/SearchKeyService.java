package projectSem4.com.service.client;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import projectSem4.com.model.entities.SearchHistory;
import projectSem4.com.model.repositories.SearchHistoryRepository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SearchKeyService {

	@Autowired
	private SearchHistoryRepository searchHistoryRepository;

	/* ================= SESSION KEY (GUEST) ================= */
	private static final String SESSION_RECENT_SEARCH_KEY = "recentSearchKeywords";

	/* ================= LẤY DỮ LIỆU ================= */

	public List<SearchHistory> getAllHistory() {
		List<SearchHistory> all = searchHistoryRepository.findAll();
		return all.stream().filter(Objects::nonNull).sorted(Comparator
				.comparing(SearchHistory::getCreateAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
				.collect(Collectors.toList());
	}

	public List<SearchHistory> findByKeyword(String keyword) {
		if (keyword == null || keyword.isBlank())
			return List.of();
		return searchHistoryRepository.findByKeyword(keyword.trim());
	}

	public List<Object[]> getTopKeywords(int limit) {
		limit = Math.max(1, Math.min(limit, 50));
		return searchHistoryRepository.findTopKeywords(limit);
	}

	/* ================= LƯU / CẬP NHẬT ================= */

	public Integer saveSearch(SearchHistory sh) {
		if (sh == null)
			return null;

		String kw = sh.getKeyWord() == null ? null : sh.getKeyWord().trim();
		if (kw == null || kw.isBlank())
			return null;

		sh.setKeyWord(kw);
		if (sh.getSearchCount() == null)
			sh.setSearchCount(1);
		sh.setCreateAt(LocalDateTime.now());

		return searchHistoryRepository.create(sh);
	}

	// Tăng search count cho keyword (popular) - guest cũng tính
	public void increaseSearchCount(String keyword) {
		if (keyword == null || keyword.isBlank())
			return;

		String kw = keyword.trim();
		if (kw.isBlank())
			return;

		try {
			// ⚠️ repo findByKeyword của bạn đang LIKE -> có thể match sai.
			// Nếu bạn đã thêm findLatestByKeywordExact thì dùng nó ở đây.
			List<SearchHistory> found = searchHistoryRepository.findByKeyword(kw);
			SearchHistory latest = (found == null || found.isEmpty()) ? null
					: found.stream().filter(Objects::nonNull).max(Comparator.comparing(SearchHistory::getCreateAt,
							Comparator.nullsLast(Comparator.naturalOrder()))).orElse(null);

			if (latest != null) {
				Integer cur = latest.getSearchCount();
				latest.setSearchCount(cur == null ? 1 : cur + 1);
				latest.setCreateAt(LocalDateTime.now());
				searchHistoryRepository.update(latest);
			} else {
				SearchHistory sh = new SearchHistory();
				sh.setKeyWord(kw);
				sh.setSearchCount(1);
				saveSearch(sh);
			}
		} catch (Exception e) {
			System.err.println("❌ increaseSearchCount error: " + e.getMessage());
		}
	}

	/**
	 * ✅ Lưu keyword recent (tối đa maxItems) - Nếu login (userId != null): lưu DB
	 * SearchHistory (Reason = "USER:<id>") - Nếu guest: lưu session list
	 * (recentSearchKeywords)
	 */
	public void saveRecentKeyword(Integer userId, HttpSession session, String keyword, int maxItems) {
		if (keyword == null)
			return;

		String kw = keyword.trim();
		if (kw.isBlank())
			return;

		maxItems = Math.max(1, Math.min(maxItems, 20));

		if (userId != null) {
			saveRecentKeywordToDb(userId, kw, maxItems);
		} else {
			saveRecentKeywordToSession(session, kw, maxItems);
		}
	}

	/* ================= RECENT KEYWORDS – SESSION (GUEST) ================= */

	@SuppressWarnings("unchecked")
	private void saveRecentKeywordToSession(HttpSession session, String kw, int maxItems) {
		if (session == null)
			return; // guest mà không có session thì bỏ qua

		Object obj = session.getAttribute(SESSION_RECENT_SEARCH_KEY);
		List<String> list = (obj instanceof List<?>) ? (List<String>) obj : new ArrayList<>();

		// remove duplicate (case-insensitive)
		list.removeIf(s -> s != null && s.equalsIgnoreCase(kw));

		// add to head
		list.add(0, kw);

		// trim
		if (list.size() > maxItems) {
			list = new ArrayList<>(list.subList(0, maxItems));
		}

		session.setAttribute(SESSION_RECENT_SEARCH_KEY, list);
	}

	/**
	 * Lấy recent keywords từ session để render dưới ô search
	 */
	@SuppressWarnings("unchecked")
	public List<String> getRecentKeywordsFromSession(HttpSession session, int limit) {
		if (session == null)
			return List.of();

		Object obj = session.getAttribute(SESSION_RECENT_SEARCH_KEY);
		if (!(obj instanceof List<?> raw))
			return List.of();

		int max = Math.max(1, Math.min(limit, 20));
		return raw.stream().filter(Objects::nonNull).map(String::valueOf).filter(s -> !s.isBlank()).limit(max)
				.collect(Collectors.toList());
	}

	/* ================= RECENT KEYWORDS – DB (LOGIN) ================= */

	private void saveRecentKeywordToDb(Integer userId, String kw, int maxItems) {
		try {
			// Lưu 1 record “recent search”
			SearchHistory sh = new SearchHistory();
			sh.setKeyWord(kw);
			sh.setSearchCount(1);
			sh.setCreateAt(LocalDateTime.now());

			// dùng Reason để gắn user (vì table chưa có UserId)
			sh.setReason("USER:" + userId);

			searchHistoryRepository.create(sh);

			// Sau khi insert, giữ tối đa maxItems record mới nhất của user
			// => xoá những record cũ hơn
			List<SearchHistory> allOfUser = searchHistoryRepository.findRecentByUserReason("USER:" + userId);
			if (allOfUser == null || allOfUser.isEmpty())
				return;

			// đã sort desc trong repo, cắt quá maxItems và xoá phần dư
			if (allOfUser.size() > maxItems) {
				List<SearchHistory> toDelete = allOfUser.subList(maxItems, allOfUser.size());
				for (SearchHistory old : toDelete) {
					if (old != null && old.getSearchId() != null) {
						searchHistoryRepository.deleteById(old.getSearchId());
					}
				}
			}
		} catch (Exception e) {
			System.err.println("❌ saveRecentKeywordToDb error: " + e.getMessage());
		}
	}

	/**
	 * Lấy recent keywords từ DB cho user (để show dưới ô search) (distinct theo
	 * keyword, mới nhất trước)
	 */
	public List<String> getRecentKeywordsOfUser(Integer userId, int limit) {
		if (userId == null)
			return List.of();
		limit = Math.max(1, Math.min(limit, 20));

		List<SearchHistory> list = searchHistoryRepository.findRecentByUserReason("USER:" + userId);
		if (list == null || list.isEmpty())
			return List.of();

		// distinct theo keyword (case-insensitive) giữ bản mới nhất
		Map<String, String> seen = new LinkedHashMap<>();
		for (SearchHistory h : list) {
			if (h == null || h.getKeyWord() == null)
				continue;
			String k = h.getKeyWord().trim();
			if (k.isBlank())
				continue;
			String keyLower = k.toLowerCase();
			if (!seen.containsKey(keyLower))
				seen.put(keyLower, k);
			if (seen.size() >= limit)
				break;
		}

		return new ArrayList<>(seen.values());
	}

	/* ================= XÓA ================= */

	public int deleteById(Long id) {
		if (id == null)
			return 0;
		return searchHistoryRepository.deleteById(id);
	}

	public int deleteAll() {
		return searchHistoryRepository.deleteAll();
	}

	// SearchKeyService.java
	public List<String> getTop5RecentKeywords() {
		// repo trả về List<SearchHistory>, mình map ra List<String> keyword cho view
		// dùng luôn
		return searchHistoryRepository.findTop5RecentDistinctKeywords().stream().map(SearchHistory::getKeyWord)
				.filter(k -> k != null && !k.isBlank()).toList();
	}

}
