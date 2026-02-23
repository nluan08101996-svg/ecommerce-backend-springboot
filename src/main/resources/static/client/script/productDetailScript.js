/* =========================
   productDetailScript.js
   - Works with NEW HTML using #variantOptions (dynamic VariantGroups)
   - Still supports fallback #colorSwatches + #sizeOptions if variantGroups empty
   - Fix: ALWAYS detect "color" key by normalizing group key (Màu, Màu sắc, Color...)
   - FIX CART (guest): save localStorage format to MATCH /cart page expectation
   ========================= */

(function() {
	const uploadsBase = "/uploads/";
	const CART_KEY = "cart";

	/* ========= Helpers ========= */
	const rmAccents = (s) =>
		(s || "")
			.toString()
			.normalize("NFD")
			.replace(/[\u0300-\u036f]/g, "");

	const norm = (s) =>
		rmAccents(String(s || "").trim().toLowerCase()).replace(/\s+/g, " ").trim();

	const normCompact = (s) => norm(s).replace(/\s+/g, "");

	const $ = (sel, root = document) => root.querySelector(sel);
	const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

	const COLOR_KEYS = ["mau", "mausac", "màu", "màusắc", "mau sac", "màu sắc", "color", "colour"];
	const SIZE_KEYS = ["kichthuoc", "kichco", "kíchthước", "kíchcỡ", "kich thuoc", "kich co", "size"];

	const isColorKey = (k) => {
		const nk = normCompact(k);
		return COLOR_KEYS.some((x) => nk.includes(normCompact(x)));
	};
	const isSizeKey = (k) => {
		const nk = normCompact(k);
		return SIZE_KEYS.some((x) => nk.includes(normCompact(x)));
	};

	function fmtMoney(n) {
		try {
			return new Intl.NumberFormat("vi-VN").format(Math.round(n || 0));
		} catch {
			return String(Math.round(n || 0));
		}
	}

	/* ========= Color parsing (for swatch background) ========= */
	const COLOR_MAP = {
		do: "#ff3b30",
		đỏ: "#ff3b30",
		red: "#ff3b30",
		xanh: "#007aff",
		"xanh duong": "#007aff",
		"xanh dương": "#007aff",
		"xanh lam": "#007aff",
		blue: "#007aff",
		"xanh la": "#34c759",
		"xanh lá": "#34c759",
		green: "#34c759",
		lime: "#00ff00",
		den: "#000",
		đen: "#000",
		black: "#000",
		trang: "#fff",
		trắng: "#fff",
		white: "#fff",
		vang: "#ffcc00",
		vàng: "#ffcc00",
		yellow: "#ffcc00",
		cam: "#ff9500",
		orange: "#ff9500",
		hong: "#ff2d55",
		hồng: "#ff2d55",
		pink: "#ff2d55",
		tim: "#af52de",
		tím: "#af52de",
		purple: "#af52de",
		magenta: "#ff00ff",
		nau: "#a2845e",
		nâu: "#a2845e",
		brown: "#a2845e",
		maroon: "#800000",
		xam: "#8e8e93",
		xám: "#8e8e93",
		ghi: "#8e8e93",
		grey: "#8e8e93",
		gray: "#8e8e93",
		bac: "#c0c0c0",
		bạc: "#c0c0c0",
		silver: "#c0c0c0",
		gold: "#ffd700",
		be: "#f5f5dc",
		beige: "#f5f5dc",
		navy: "#001f3f",
		teal: "#008080",
		cyan: "#00ffff",
		olive: "#808000",
	};

	function parseColor(raw) {
		if (!raw) return null;
		let s = String(raw).trim();
		if (s.includes("/")) s = s.split("/")[0].trim();

		if (/^#?[0-9a-f]{3}$/i.test(s) || /^#?[0-9a-f]{6}$/i.test(s)) {
			let hex = s.replace("#", "");
			if (hex.length === 3) hex = hex.split("").map((c) => c + c).join("");
			return "#" + hex;
		}
		const n = norm(s);
		if (COLOR_MAP[n]) return COLOR_MAP[n];

		const t = document.createElement("span");
		t.style.color = s;
		return t.style.color ? s : null;
	}

	/* ========= Parse varianName ========= */
	function parseNamePayload(raw) {
		const out = {};
		if (!raw) return out;
		const s = String(raw).trim();
		try {
			const obj = JSON.parse(s);
			if (obj && typeof obj === "object" && !Array.isArray(obj)) return obj;
		} catch (_) { }

		s.split(/\s*[|;/,]\s*/g)
			.map((x) => x.trim())
			.filter(Boolean)
			.forEach((p) => {
				const kv = p.split(/\s*[:=]\s*/g);
				if (kv.length >= 2) {
					const key = (kv[0] || "").trim();
					const val = kv.slice(1).join(":").trim();
					if (key && val) out[key] = val;
				}
			});
		return out;
	}

	/* ========= Read variants from hidden DOM ========= */
	const variants = $$("#variantData .v-item").map((el) => {
		const attrs = parseNamePayload(el.getAttribute("data-name"));
		return {
			id: el.dataset.id ? String(el.dataset.id) : null,
			price: el.dataset.price != null && el.dataset.price !== "" ? Number(el.dataset.price) : null,
			image: el.dataset.image || null,
			attrs,
			rawName: el.getAttribute("data-name") || "",
		};
	});

	const priceEl = $("#priceDisplay");
	const originalEl = $("#priceOriginal");
	const variantIdInput = $("#variantIdInput");

	function setImageByVariant(v) {
		if (!v || !v.image) return;
		const url = v.image.startsWith("http") ? v.image : uploadsBase + v.image;

		const mainImg =
			$(".modal-gallery-slider .gallery .swiper-wrapper .swiper-slide-active img") ||
			$(".modal-gallery-slider .gallery .swiper-wrapper .swiper-slide img") ||
			$(".modal-gallery-slider .gallery img");
		if (mainImg) mainImg.src = url;

		const firstThumb =
			$(".modal-gallery-slider .gallery-thumbs .swiper-wrapper .swiper-slide img") ||
			$(".modal-gallery-slider .gallery-thumbs img");
		if (firstThumb) firstThumb.src = url;
	}

	const selectedByGroup = {};
	let currentVariant = null;

	function normalizeValue(v) {
		if (v == null) return "";
		let s = String(v).trim();
		if (s.includes("/")) s = s.split("/")[0].trim();
		return s;
	}

	function valueEquals(a, b) {
		return norm(normalizeValue(a)) === norm(normalizeValue(b));
	}

	function pickVariant() {
		if (!variants.length) return null;

		const selectedKeys = Object.keys(selectedByGroup).filter(
			(k) => selectedByGroup[k] != null && selectedByGroup[k] !== ""
		);

		if (!selectedKeys.length) {
			return variants.find((x) => x.price != null && !isNaN(x.price) && x.price > 0) || variants[0];
		}

		const exact = variants.find((v) => {
			if (!v.attrs) return false;
			return selectedKeys.every((gKey) => {
				const wantKey = normCompact(gKey);
				const hitEntry = Object.entries(v.attrs).find(([k]) => normCompact(k) === wantKey);
				if (!hitEntry) return false;
				return valueEquals(hitEntry[1], selectedByGroup[gKey]);
			});
		});
		if (exact) return exact;

		let best = null;
		let bestScore = -1;
		for (const v of variants) {
			let score = 0;
			for (const gKey of selectedKeys) {
				const wantKey = normCompact(gKey);
				const hitEntry = Object.entries(v.attrs || {}).find(([k]) => normCompact(k) === wantKey);
				if (hitEntry && valueEquals(hitEntry[1], selectedByGroup[gKey])) score++;
			}
			const priceOk = v.price != null && !isNaN(v.price) && v.price > 0 ? 1 : 0;
			const rank = score * 10 + priceOk;
			if (rank > bestScore) {
				bestScore = rank;
				best = v;
			}
		}
		return best || variants[0];
	}

	function applySelection() {
		const v = pickVariant();
		if (!v) return;
		currentVariant = v;
		if (variantIdInput) variantIdInput.value = v.id || "";

		if (priceEl && v.price != null && !isNaN(v.price)) {
			priceEl.textContent = fmtMoney(v.price);
		}

		setImageByVariant(v);

		document.dispatchEvent(new CustomEvent("variant:change", { detail: { price: v.price, id: v.id } }));
	}

	function initDynamicVariantOptions() {
		const root = $("#variantOptions");
		if (!root) return false;

		const groupEls = $$(".variant-group[data-group]", root);
		if (!groupEls.length) return false;

		function findAttrKeyInVariant(attrs, groupKey) {
			if (!attrs) return null;
			const want = normCompact(groupKey);

			for (const k of Object.keys(attrs)) {
				if (normCompact(k) === want) return k;
			}
			if (isColorKey(groupKey)) {
				const hit = Object.keys(attrs).find((k) => isColorKey(k));
				if (hit) return hit;
			}
			if (isSizeKey(groupKey)) {
				const hit = Object.keys(attrs).find((k) => isSizeKey(k));
				if (hit) return hit;
			}
			const hit2 = Object.keys(attrs).find((k) => normCompact(k).includes(want) || want.includes(normCompact(k)));
			return hit2 || null;
		}

		groupEls.forEach((groupEl) => {
			const groupKey = groupEl.getAttribute("data-group") || "";
			const isColor = isColorKey(groupKey);

			const valueEls = $$(".variantValue", groupEl);
			valueEls.forEach((el) => {
				const rawVal = el.getAttribute("data-value") || el.textContent || "";
				const val = normalizeValue(rawVal);
				el.style.cursor = "pointer";

				if (isColor) {
					const bg = parseColor(val);
					if (bg) {
						el.style.backgroundColor = bg;
						el.style.width = "32px";
						el.style.height = "32px";
						el.style.borderRadius = "999px";
						el.style.padding = "0";
						el.style.display = "inline-flex";
						el.style.alignItems = "center";
						el.style.justifyContent = "center";
						el.style.border = "1px solid rgba(0,0,0,0.2)";
						el.title = val;
						el.textContent = "";
					}
				}
			});

			groupEl.addEventListener("click", (e) => {
				const el = e.target.closest(".variantValue");
				if (!el) return;

				const vVal = normalizeValue(el.getAttribute("data-value") || el.textContent || "");
				$$(".variantValue", groupEl).forEach((x) => x.classList.remove("active"));
				el.classList.add("active");

				selectedByGroup[groupKey] = vVal;
				applySelection();
			});
		});

		const initV = variants.find((x) => x.price != null && !isNaN(x.price) && x.price > 0) || variants[0];
		if (!initV) return true;

		groupEls.forEach((groupEl) => {
			const groupKey = groupEl.getAttribute("data-group") || "";
			const valueEls = $$(".variantValue", groupEl);
			if (!valueEls.length) return;

			const act = valueEls.find((x) => x.classList.contains("active"));
			if (act) {
				selectedByGroup[groupKey] = normalizeValue(act.getAttribute("data-value") || act.textContent || "");
				return;
			}

			const attrKey = findAttrKeyInVariant(initV.attrs, groupKey);
			let pick = null;

			if (attrKey) {
				const targetVal = normalizeValue(initV.attrs[attrKey]);
				pick = valueEls.find((x) => {
					const v = normalizeValue(x.getAttribute("data-value") || x.textContent || "");
					return valueEquals(v, targetVal);
				});
			}

			pick = pick || valueEls[0];
			pick.classList.add("active");
			selectedByGroup[groupKey] = normalizeValue(pick.getAttribute("data-value") || pick.textContent || "");
		});

		applySelection();
		return true;
	}

	function initFallbackColorSize() {
		const colorRoot = $("#colorSwatches");
		const sizeRoot = $("#sizeOptions");
		if (!colorRoot && !sizeRoot) {
			applySelection();
			return;
		}

		let selectedColor = null;
		let selectedSize = null;

		const getColorFromVariant = (v) => {
			const hit = Object.entries(v.attrs || {}).find(([k]) => isColorKey(k));
			return hit ? normalizeValue(hit[1]) : null;
		};
		const getSizeFromVariant = (v) => {
			const hit = Object.entries(v.attrs || {}).find(([k]) => isSizeKey(k));
			return hit ? normalizeValue(hit[1]) : null;
		};

		function pickVariantFallback() {
			if (!variants.length) return null;
			let list = variants.slice();
			if (selectedColor) list = list.filter((v) => valueEquals(getColorFromVariant(v), selectedColor));
			if (selectedSize) list = list.filter((v) => valueEquals(getSizeFromVariant(v), selectedSize));
			if (list.length) return list[0];

			if (selectedColor) {
				const byColor = variants.filter((v) => valueEquals(getColorFromVariant(v), selectedColor));
				if (byColor.length) return byColor[0];
			}
			if (selectedSize) {
				const bySize = variants.filter((v) => valueEquals(getSizeFromVariant(v), selectedSize));
				if (bySize.length) return bySize[0];
			}
			return variants.find((x) => x.price != null && x.price > 0) || variants[0];
		}

		function applyFallback() {
			const v = pickVariantFallback();
			if (!v) return;
			currentVariant = v;
			if (variantIdInput) variantIdInput.value = v.id || "";
			if (priceEl && v.price != null && !isNaN(v.price)) priceEl.textContent = fmtMoney(v.price);
			setImageByVariant(v);
			document.dispatchEvent(new CustomEvent("variant:change", { detail: { price: v.price, id: v.id } }));
		}

		if (colorRoot) {
			$$(".colorValue", colorRoot).forEach((el) => {
				const val = el.dataset.value || el.getAttribute("title") || el.textContent || "";
				const bg = parseColor(val);
				if (bg) {
					el.style.backgroundColor = bg;
					el.textContent = "";
					el.title = val;
				}
			});

			colorRoot.addEventListener("click", (e) => {
				const el = e.target.closest(".colorValue");
				if (!el) return;
				$$(".colorValue", colorRoot).forEach((x) => x.classList.remove("active"));
				el.classList.add("active");
				selectedColor = normalizeValue(el.dataset.value || el.getAttribute("title") || "");
				applyFallback();
			});
		}

		if (sizeRoot) {
			sizeRoot.addEventListener("click", (e) => {
				const el = e.target.closest(".sizeValue");
				if (!el) return;
				$$(".sizeValue", sizeRoot).forEach((x) => x.classList.remove("active"));
				el.classList.add("active");
				selectedSize = normalizeValue(el.dataset.value || el.textContent || "");
				applyFallback();
			});
		}

		const initV = variants.find((x) => x.price != null && x.price > 0) || variants[0];
		if (initV) {
			selectedColor = getColorFromVariant(initV);
			selectedSize = getSizeFromVariant(initV);
		}

		if (colorRoot) {
			const items = $$(".colorValue", colorRoot);
			const matched = selectedColor
				? items.find((x) => valueEquals(x.dataset.value || x.getAttribute("title") || "", selectedColor))
				: null;
			(matched || items[0])?.classList.add("active");
		}
		if (sizeRoot) {
			const items = $$(".sizeValue", sizeRoot);
			const matched = selectedSize
				? items.find((x) => valueEquals(x.dataset.value || x.textContent || "", selectedSize))
				: null;
			(matched || items[0])?.classList.add("active");
		}

		applyFallback();
	}

	(function initVariantsUI() {
		if (!variants.length) return;
		const ok = initDynamicVariantOptions();
		if (!ok) initFallbackColorSize();
	})();

	/* =========================
	   CART HELPERS (MATCH CART FORMAT)
	   - Save localStorage EXACTLY like:
		 { "items": [ { variantId, quantity, productId, productName, variantName, imageVariant, price, shopId, shopName, ... } ] }
	   ========================= */

	function safeJsonParse(txt, fallback) {
		try {
			return JSON.parse(txt);
		} catch {
			return fallback;
		}
	}

	// ============ Add to Cart ============
	const btnAdd = $('#btnAddToCart');
	if (btnAdd) {
		btnAdd.addEventListener('click', () => {
			const v = pickVariant();
			if (!v || !v.id) { alert('Không tìm thấy biến thể phù hợp!'); return; }
			const variantId = Number(v.id);
			let quantity = parseInt($('#qtyInput')?.value || '1', 10);

			if (isLoggedIn) addToCartServer(variantId, quantity);
			else addToCartLocal(variantId, quantity);
		});
	}

	function getCart() {
		let cart = localStorage.getItem("cart");
		return cart ? JSON.parse(cart) : { items: [] };
	}
	function saveCart(cart) { localStorage.setItem("cart", JSON.stringify(cart)); }
	function addToCartLocal(variantId, quantity) {
		let cart = getCart();
		let item = cart.items.find(i => i.variantId === variantId);
		if (item) item.quantity += quantity; else cart.items.push({ variantId, quantity });
		saveCart(cart);
		Swal.fire({
			icon: 'success',
			title: 'Success!',
			text: 'Added to cart successfully!',
			timer: 2000,
			showConfirmButton: false
		}).then(() => {
			$('#adminRejectModal' + refundId).modal('hide');

		});

	}
	function addToCartServer(variantId, quantity) {
		fetch("/cart/add", {
			method: "POST", headers: { "Content-Type": "application/json" },
			body: JSON.stringify({ variantId, quantity })
		}).then(r => r.json()).then(d => {
			if (!d.success) {

				Swal.fire({
					icon: 'info',
					title: 'Failed!',
					text: d.message || 'Added to cart failed!',
					timer: 2000,
					showConfirmButton: false
				})
				return;
			}
			Swal.fire({
				icon: 'success',
				title: 'Success!',
				text: d.message || 'Added to cart successfully!',
				timer: 2000,
				showConfirmButton: false
			});

		}).catch(console.error);
	}


	/* ========= Reviews (AJAX + Lightbox) ========= */
	const productId = $("#productId")?.value;
	let currentPage = 1,
		pageSize = 6;

	const elList = $("#rvList"),
		elAvg = $("#rvAvg"),
		elTot = $("#rvTotal"),
		elPage = $("#rvPage"),
		btnPrev = $("#rvPrev"),
		btnNext = $("#rvNext"),
		elPaging = $("#rvPaging");

	let mediaList = [],
		mediaIndex = 0;
	const lb = {
		root: $("#rvLightbox"),
		overlay: $("#rvLbOverlay"),
		close: $("#rvLbClose"),
		prev: $("#rvLbPrev"),
		next: $("#rvLbNext"),
		img: $("#rvLbImg"),
		vid: $("#rvLbVid"),
		cap: $("#rvLbCap"),
	};

	function openLightbox(i) {
		if (!mediaList.length) return;
		mediaIndex = Math.max(0, Math.min(i, mediaList.length - 1));
		renderLb();
		lb.root.classList.remove("hidden");
		document.body.classList.add("rv-no-scroll");
	}
	function closeLightbox() {
		lb.root.classList.add("hidden");
		document.body.classList.remove("rv-no-scroll");
		try {
			lb.vid.pause();
		} catch { }
	}
	function renderLb() {
		const it = mediaList[mediaIndex];
		if (!it) return;
		lb.img.classList.add("hidden");
		lb.vid.classList.add("hidden");
		try {
			lb.vid.pause();
		} catch { }

		if (it.type === "video") {
			lb.vid.src = it.src;
			lb.vid.classList.remove("hidden");
		} else {
			lb.img.src = it.src;
			lb.img.classList.remove("hidden");
		}
		lb.cap.textContent = it.caption || "";
	}
	function nextMedia() {
		if (!mediaList.length) return;
		mediaIndex = (mediaIndex + 1) % mediaList.length;
		renderLb();
	}
	function prevMedia() {
		if (!mediaList.length) return;
		mediaIndex = (mediaIndex - 1 + mediaList.length) % mediaList.length;
		renderLb();
	}

	lb.close?.addEventListener("click", closeLightbox);
	lb.overlay?.addEventListener("click", closeLightbox);
	lb.next?.addEventListener("click", nextMedia);
	lb.prev?.addEventListener("click", prevMedia);
	document.addEventListener("keydown", (e) => {
		if (lb.root?.classList.contains("hidden")) return;
		if (e.key === "Escape") closeLightbox();
		else if (e.key === "ArrowRight") nextMedia();
		else if (e.key === "ArrowLeft") prevMedia();
	});

	const starHtml = (n) =>
		Array.from({ length: Math.max(0, Math.min(5, parseInt(n || 0, 10))) })
			.map(() => "&#9733;")
			.join("");

	const mediaHtml = (medias) => {
		if (!Array.isArray(medias) || !medias.length) return "";
		return (
			`<div class="rv-medias d-flex flex-wrap gap-2 mt-2">` +
			medias
				.map((m) => {
					const url = `/uploads/reviews/${m.mediaUrl}`;
					return Number(m.type) === 1
						? `<video class="me-2 mb-2 rounded" width="96" height="96" muted playsinline src="${url}"></video>`
						: `<img class="me-2 mb-2 rounded" src="${url}" alt="media">`;
				})
				.join("") +
			`</div>`
		);
	};

	function rebuildMediaList() {
		mediaList = [];
		document.querySelectorAll("#rvList .rv-item").forEach((item) => {
			const user = item.querySelector("strong")?.textContent?.trim() || "Người dùng";
			const date = item.querySelector("small.text-muted")?.textContent?.trim() || "";
			const caption = [user, date].filter(Boolean).join(" • ");

			item.querySelectorAll(".rv-medias img").forEach((img) => {
				const src = img.getAttribute("src");
				if (src) mediaList.push({ src, type: "image", caption });
			});
			item.querySelectorAll(".rv-medias video").forEach((v) => {
				const src = v.getAttribute("src");
				if (src) mediaList.push({ src, type: "video", caption });
			});
		});
	}

	async function loadReviews(page = 1) {
		if (!productId || !elList) return;

		try {
			const res = await fetch(`/productdetails/${productId}/reviews?page=${page}&size=${pageSize}`);
			const json = await res.json();

			const list = json?.data || [];
			const total = json?.total || 0;
			const avg = json?.averageRating != null ? Number(json.averageRating).toFixed(1) : "—";

			if (elAvg) elAvg.textContent = avg;
			if (elTot) elTot.textContent = String(total);

			elList.innerHTML = list.length
				? list
					.map((rv) => {
						const name = rv.userName?.trim() || "Người dùng";
						const date = rv.createdAt ? String(rv.createdAt).replace("T", " ").substring(0, 16) : "";
						const stars = starHtml(rv.rating);
						const text = rv.reviewText || "";
						return `
          <div class="rv-item pt-3 mt-3">
            <div class="d-flex justify-content-between">
              <strong>${name}</strong>
              <small class="text-muted">${date}</small>
            </div>
            <div class="my-1 rv-stars">${stars}</div>
            <div>${text}</div>
            ${mediaHtml(rv.medias)}
          </div>`;
					})
					.join("")
				: `<div class="rv-empty">Chưa có đánh giá cho sản phẩm này.</div>`;

			const totalPages = Math.max(1, Math.ceil(total / pageSize));
			currentPage = Math.min(Math.max(1, page), totalPages);

			if (elPage) elPage.textContent = String(currentPage);
			if (elPaging) {
				if (totalPages > 1) {
					elPaging.style.display = "";
					if (btnPrev) btnPrev.disabled = currentPage <= 1;
					if (btnNext) btnNext.disabled = currentPage >= totalPages;
				} else {
					elPaging.style.display = "none";
				}
			}

			rebuildMediaList();
		} catch (e) {
			console.error("Load reviews error:", e);
		}
	}

	btnPrev?.addEventListener("click", () => loadReviews(currentPage - 1));
	btnNext?.addEventListener("click", () => loadReviews(currentPage + 1));

	$("#rvList")?.addEventListener("click", (e) => {
		const t = e.target;
		if (!(t instanceof Element)) return;

		if (t.matches(".rv-medias img, .rv-medias video")) {
			rebuildMediaList();
			const src = t.getAttribute("src");
			const type = t.tagName.toLowerCase() === "video" ? "video" : "image";
			const idx = mediaList.findIndex((m) => m.src === src && m.type === type);
			openLightbox(idx >= 0 ? idx : 0);
		}
	});

	document.addEventListener("DOMContentLoaded", rebuildMediaList);

	/* ========= Product Option JSON render ========= */
	document.addEventListener("DOMContentLoaded", () => {
		const field = $("#productOptionJson");
		if (!field) return;

		try {
			const txt = field.value;
			if (!txt) return;

			const opts = JSON.parse(txt);
			const ul = $("#productOptionList");
			if (!ul) return;

			ul.innerHTML = "";
			for (const [k, v] of Object.entries(opts)) {
				const li = document.createElement("li");
				li.innerHTML = `<span class="key">${k}:</span> <span class="value">${v}</span>`;
				ul.appendChild(li);
			}
		} catch (e) {
			console.error("Lỗi parse productOption:", e);
		}
	});

	/* ========= Flash Sale pricing ========= */
	(function initFlashSalePricing() {
		if (!priceEl) return;

		const fsPerc = Number(priceEl.getAttribute("data-fs-percern") || 0);
		if (!fsPerc || fsPerc <= 0) {
			if (originalEl) {
				originalEl.style.display = "none";
				originalEl.style.textDecoration = "";
				originalEl.textContent = "";
			}
			priceEl.style.textDecoration = "none";
			return;
		}

		const applySale = (base) => {
			const baseNum = Number(base || 0);
			if (!baseNum || baseNum <= 0) return;

			const sale = Math.max(0, (baseNum * (100 - fsPerc)) / 100.0);
			priceEl.textContent = fmtMoney(sale);
			priceEl.style.textDecoration = "none";

			if (originalEl) {
				originalEl.textContent = fmtMoney(baseNum);
				originalEl.style.display = "";
				originalEl.style.textDecoration = "line-through";
				originalEl.style.opacity = "0.7";
			}
		};

		if (currentVariant && currentVariant.price != null) applySale(currentVariant.price);
		else {
			const base = Number(String(priceEl.textContent || "").replace(/[^\d.]/g, "")) || 0;
			if (base > 0) applySale(base);
		}

		document.addEventListener("variant:change", (e) => {
			const vPrice = e?.detail?.price;
			if (vPrice != null && !isNaN(vPrice) && Number(vPrice) > 0) applySale(Number(vPrice));
		});
	})();
})();
