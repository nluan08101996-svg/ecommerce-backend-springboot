(function() {
	const chatWidget = document.getElementById('chatWidget');
	if (!chatWidget) return; // ✅ guard: không có widget thì thôi, tránh bể UI

	const chatToggleBtn = document.getElementById('chatToggleBtn');
	const chatConvList = document.getElementById('chatConvList');
	const chatConvSearch = document.getElementById('chatConvSearch');
	const chatThreadTitle = document.getElementById('chatThreadTitle');
	const chatThreadSub = document.getElementById('chatThreadSub');
	const chatMessages = document.getElementById('chatMessages');
	const chatEmpty = document.getElementById('chatEmpty');
	const chatInput = document.getElementById('chatInput');
	const chatSendBtn = document.getElementById('chatSendBtn');
	const chatWidgetPreview = document.getElementById('chatWidgetPreview');
	const chatFileInput = document.getElementById('chatWidgetFileInput');
	const chatAttachBtn = document.getElementById('chatAttachBtn');
	const chatEmojiBtn = document.getElementById('chatEmojiBtn');
	const chatEmojiPop = document.getElementById('chatEmojiPop');
	const chatEmojiGrid = document.getElementById('chatEmojiGrid');
	const currentUserInput = document.getElementById('currentUserId');
	const chatProductCard = document.getElementById('chatProductCard');

	// Kiểm tra người dùng đã đăng nhập chưa
	let currentUserId = null;
	if (currentUserInput && currentUserInput.value) {
		const parsed = parseInt(currentUserInput.value, 10);
		if (!isNaN(parsed)) currentUserId = parsed;
	}

	const isLoggedIn = currentUserId && Number(currentUserId) > 0;

	let currentConversationId = null;
	const lastMessageTimeMap = new Map();
	let pollIntervalId = null;
	let previewObjectUrl = null;
	let convCache = [];

	// Kiểm tra trạng thái chat widget khi tải lại trang
	const chatWidgetState = localStorage.getItem('chatWidgetState');
	if (chatWidgetState === 'minimized') {
		minimizeChat();  // Thu nhỏ widget nếu trạng thái là "minimized"
	} else {
		showChat();  // Mở widget nếu trạng thái là "open"
	}

	function showChat() {
		chatWidget.classList.remove('hidden');
		chatWidget.classList.remove('minimized');
		if (chatToggleBtn) chatToggleBtn.textContent = '▾';

		// Lưu trạng thái widget (mở) vào localStorage
		localStorage.setItem('chatWidgetState', 'open');
	}

	function minimizeChat() {
		chatWidget.classList.remove('hidden');
		chatWidget.classList.add('minimized');
		closeEmoji();
		if (chatToggleBtn) chatToggleBtn.textContent = 'Chat';

		// Lưu trạng thái widget (thu nhỏ) vào localStorage
		localStorage.setItem('chatWidgetState', 'minimized');
	}

	function scrollToBottom() {
		if (!chatMessages) return;
		chatMessages.scrollTop = chatMessages.scrollHeight;
	}

	function formatTime(isoString) {
		if (!isoString) return '';
		const date = new Date(isoString);
		return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
	}

	function escapeHtml(str) {
		if (!str) return '';
		return str.replace(/[&<>"']/g, (c) => ({
			'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
		}[c]));
	}

	function redirectToLogin() {
		const redirectUrl = encodeURIComponent(window.location.pathname + window.location.search);
		window.location.href = '/login?redirect=' + redirectUrl;
	}

	async function fetchJsonOrRedirect(url, options) {
		const opts = options || {};
		opts.credentials = opts.credentials || 'same-origin';

		const headers = new Headers(opts.headers || {});
		headers.set('Accept', 'application/json');
		headers.set('X-Requested-With', 'XMLHttpRequest');
		opts.headers = headers;
		var i = 1;
		console.log("url " + i + ": " + url);
		const resp = await fetch(url, opts);
		

		if (resp.status === 404) {
			const t = await resp.text();
			console.error('404 Not found:', url, t);
			alert('API not found: ' + url);
			return null;
		}

		if (resp.status === 401 || resp.status === 403) {
			alert('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
	//		redirectToLogin();
			return null;
		}

		const ct = resp.headers.get('content-type') || '';
		if (!ct.includes('application/json')) {
			const t = await resp.text();
			console.error('Non-JSON response:', resp.status, t);
			alert('Phiên đăng nhập đã hết hạn hoặc server đang redirect. Vui lòng đăng nhập lại.');
		//	redirectToLogin();
			return null;
		}

		const data = await resp.json();
		return { resp, data };
	}

	/* ========= Conversation List ========= */
	function avatarFallback(name) {
		const s = (name || '').trim();
		if (!s) return '?';
		const parts = s.split(/\s+/);
		const first = parts[0]?.[0] || '';
		const last = parts.length > 1 ? parts[parts.length - 1][0] : '';
		return (first + last).toUpperCase() || s[0].toUpperCase();
	}

	function renderConversationList(list) {
		if (!chatConvList) return;
		chatConvList.innerHTML = '';

		(list || []).forEach(c => {
			const item = document.createElement('div');
			item.className = 'chat-conv-item' + (String(c.conversationId) === String(currentConversationId) ? ' active' : '');
			item.setAttribute('data-conv-id', c.conversationId);

			const avatar = document.createElement('div');
			avatar.className = 'chat-conv-avatar';
			if (c.avatarUrl) {
				avatar.innerHTML = `<img src="${encodeURIComponent(c.avatarUrl)}" alt="avatar">`;
			} else {
				avatar.textContent = avatarFallback(c.title || c.shopName || 'Shop');
			}

			const meta = document.createElement('div');
			meta.className = 'chat-conv-meta';

			const top = document.createElement('div');
			top.className = 'chat-conv-topline';

			const name = document.createElement('div');
			name.className = 'chat-conv-name';
			name.textContent = c.title || c.shopName || ('Conversation #' + c.conversationId);

			const time = document.createElement('div');
			time.className = 'chat-conv-time';
			time.textContent = formatTime(c.lastMessageAt);

			top.appendChild(name);
			top.appendChild(time);

			const bottom = document.createElement('div');
			bottom.className = 'chat-conv-previewline';

			const preview = document.createElement('div');
			preview.className = 'chat-conv-preview';
			preview.textContent = c.lastMessagePreview || '';

			const unread = document.createElement('div');
			unread.className = 'chat-conv-unread';
			if (c.unreadCount && Number(c.unreadCount) > 0) {
				unread.style.display = 'inline-block';
				unread.textContent = c.unreadCount > 99 ? '99+' : String(c.unreadCount);
			}

			bottom.appendChild(preview);
			bottom.appendChild(unread);

			meta.appendChild(top);
			meta.appendChild(bottom);

			item.appendChild(avatar);
			item.appendChild(meta);

			item.addEventListener('click', async () => {
				await openConversation(c.conversationId, c);
			});

			chatConvList.appendChild(item);
		});
	}

	function applyConvSearchFilter() {
		const q = (chatConvSearch?.value || '').trim().toLowerCase();
		if (!q) { renderConversationList(convCache); return; }

		const filtered = convCache.filter(c => {
			const t = (c.title || c.shopName || '').toLowerCase();
			const p = (c.lastMessagePreview || '').toLowerCase();
			return t.includes(q) || p.includes(q);
		});

		renderConversationList(filtered);
	}

	async function loadConversationList() {
		try {
			const res = await fetchJsonOrRedirect('/chat/conversations', { method: 'GET' });
			if (!res) return;

			const { data } = res;
			if (!data.success || !Array.isArray(data.data)) return;

			convCache = data.data;
			renderConversationList(convCache);
			applyConvSearchFilter();
		} catch (e) {
			console.error('Load conversations error', e);
		}
	}

	/* ========= Messages ========= */
	function renderMessages(messages) {
		if (!chatMessages) return;

		(messages || []).forEach(msg => {
			const div = document.createElement('div');
			div.classList.add('chat-message');

			const isMe = Number(msg.senderId) === Number(currentUserId);
			div.classList.add(isMe ? 'me' : 'other');

			let inner = '';

			if (msg.content && msg.content.trim() !== '') {
				inner += `<div>${escapeHtml(msg.content)}</div>`;
			}

			if (msg.mediaUrl) {
				const src = msg.mediaUrl; // Use the path directly without encoding it
				if (Number(msg.mediaType) === 2) {
					inner += `
		    <video controls playsinline style="max-width:240px;border-radius:10px;display:block;margin-top:6px;">
		      <source src="${src}">
		    </video>
		  `;
				} else {
					inner += `
		    <img src="${src}" alt="image" style="max-width:220px;border-radius:10px;display:block;margin-top:6px;">
		  `;
				}
			}

			inner += `<span class="chat-message-time">${formatTime(msg.createdAt)}</span>`;
			div.innerHTML = inner;

			chatMessages.appendChild(div);

			if (msg.createdAt) lastMessageTimeMap.set(String(currentConversationId), msg.createdAt);
		});

		scrollToBottom();
	}

	async function loadAllMessages() {
		if (!currentConversationId || !chatMessages) return;

		chatMessages.innerHTML = '';
		if (chatEmpty) chatEmpty.style.display = 'none';

		lastMessageTimeMap.set(String(currentConversationId), null);

		try {
			const res = await fetchJsonOrRedirect(`/chat/${currentConversationId}/messages`, { method: 'GET' });
			if (!res) return;

			const { data } = res;
			if (data.success && Array.isArray(data.data)) {
				renderMessages(data.data);
			}
		} catch (e) {
			console.error('Load messages error', e);
		}
	}

	async function loadProductCard() {
		if (!currentConversationId || !chatProductCard) return;

		chatProductCard.style.display = 'none';
		chatProductCard.innerHTML = '';

		try {
			const res = await fetchJsonOrRedirect(`/chat/${currentConversationId}/product-card`, { method: 'GET' });
			if (!res) return;

			const { data } = res;
			if (!data.success || !data.data) return;

			const p = data.data;
			const img = p.image ? `${encodeURIComponent(p.image)}` : '/images/no-image.png';
			const url = `/productdetails/${p.productId}`;

			const minP = p.minPrice ?? '';
			const maxP = p.maxPrice ?? '';
			const priceText = (minP !== '' && maxP !== '' && String(minP) !== String(maxP))
				? `${minP} - ${maxP}`
				: (minP || maxP || '');

			chatProductCard.innerHTML = `
        <a href="${url}" target="_blank">
          <img src="${img}" alt="">
          <div>
            <div class="name">${escapeHtml(p.productName || '')}</div>
            <div class="price">${escapeHtml(priceText)}</div>
          </div>
        </a>
      `;
			chatProductCard.style.display = 'block';
		} catch (e) {
			console.error('loadProductCard error', e);
		}
	}

	function stopPolling() {
		if (pollIntervalId) {
			clearInterval(pollIntervalId);
			pollIntervalId = null;
		}
	}

	function startPolling() {
		stopPolling();
		if (!currentConversationId) return;

		pollIntervalId = setInterval(async () => {
			try {
				const last = lastMessageTimeMap.get(String(currentConversationId));
				const url = last
					? `/chat/${currentConversationId}/messages/new?after=${encodeURIComponent(last)}`
					: `/chat/${currentConversationId}/messages/new`;

				const res = await fetchJsonOrRedirect(url, { method: 'GET' });
				if (!res) return;

				const { data } = res;
				if (data.success && Array.isArray(data.data) && data.data.length > 0) {
					renderMessages(data.data);
					await loadConversationList();
				}
			} catch (e) {
				console.error('Polling error', e);
			}
		}, 2500);
	}

	async function openConversation(conversationId, convMeta) {
		currentConversationId = conversationId;

		renderConversationList(convCache);
		applyConvSearchFilter();

		const title = convMeta?.title || convMeta?.shopName || ('Conversation #' + conversationId);
		if (chatThreadTitle) chatThreadTitle.textContent = title;
		if (chatThreadSub) chatThreadSub.textContent = 'Conversation ID: ' + conversationId;

		showChat();
		await loadProductCard();
		await loadAllMessages();
		startPolling();
	}

	/* ========= Attachment Preview ========= */
	function clearPreviewObjectUrl() {
		if (previewObjectUrl) {
			URL.revokeObjectURL(previewObjectUrl);
			previewObjectUrl = null;
		}
	}

	function setWidgetPendingFile(file) {
		if (!chatFileInput) return;

		if (file) {
			const dt = new DataTransfer();
			dt.items.add(file);
			chatFileInput.files = dt.files;
		} else {
			chatFileInput.value = '';
		}
		renderWidgetPreview(file);
	}

	function renderWidgetPreview(file) {
		if (!chatWidgetPreview) return;

		chatWidgetPreview.innerHTML = '';
		clearPreviewObjectUrl();
		if (!file) return;

		previewObjectUrl = URL.createObjectURL(file);

		if (file.type.startsWith('image/')) {
			chatWidgetPreview.innerHTML = `<img src="${previewObjectUrl}" alt="preview">`;
		} else if (file.type.startsWith('video/')) {
			chatWidgetPreview.innerHTML = `<video src="${previewObjectUrl}" controls playsinline></video>`;
		}

		const rm = document.createElement('span');
		rm.className = 'remove';
		rm.textContent = 'Remove attachment';
		rm.onclick = () => setWidgetPendingFile(null);
		chatWidgetPreview.appendChild(rm);
	}

	if (chatFileInput) {
		chatFileInput.addEventListener('change', () => {
			const file = chatFileInput.files && chatFileInput.files[0] ? chatFileInput.files[0] : null;
			renderWidgetPreview(file);
		});
	}

	/* ========= Send ========= */
	async function sendMessage() {
		if (!currentConversationId) {
			alert('Bạn cần chọn một cuộc hội thoại bên trái (hoặc bấm "Chat ngay" để tạo mới).');
			return;
		}

		const text = (chatInput?.value || '').trim();
		const file = (chatFileInput && chatFileInput.files && chatFileInput.files.length > 0)
			? chatFileInput.files[0]
			: null;

		if (!text && !file) return;

		const formData = new FormData();
		if (text) formData.append('content', text);
		if (file) formData.append('mediaFile', file);

		try {
			const res = await fetchJsonOrRedirect(`/chat/${currentConversationId}/send`, {
				method: 'POST',
				body: formData
			});
			if (!res) return;

			const { resp, data } = res;
			if (!resp.ok || !data.success) {
				alert(data.message || 'Send failed');
				return;
			}

			renderMessages([data.data]);

			if (chatWidgetPreview) chatWidgetPreview.innerHTML = '';
			clearPreviewObjectUrl();
			if (chatInput) chatInput.value = '';
			if (chatFileInput) chatFileInput.value = '';

			closeEmoji();
			await loadConversationList();
		} catch (e) {
			console.error('Send message error', e);
			alert('Error sending message');
		}
	}

	/* ========= Start chat from buttons ========= */
	/*function bindChatButtons() {
		const chatButtons = document.querySelectorAll('.btn-chat-now');
		chatButtons.forEach(btn => {
			btn.addEventListener('click', async function() {
				
				console.log("da vao");
				if (!currentUserId || Number(currentUserId) < 1) {
					alert('Bạn cần đăng nhập để chat với shop.');
					// Chuyển hướng đến trang đăng nhập nếu người dùng chưa đăng nhập
					redirectToLogin();
					return;
				}

				// Nếu đã đăng nhập, mở chat và lưu trạng thái
				showChat();
				localStorage.setItem('chatWidgetState', 'open');  // Lưu trạng thái là mở chat
			});
		});
	}*/
	
	function bindChatButtons() {
	    const chatButtons = document.querySelectorAll('.btn-chat-now');

	    chatButtons.forEach(btn => {
	      btn.addEventListener('click', async function () {
	        if (typeof isLoggedIn === 'undefined' || !isLoggedIn) {
	          alert('Bạn cần đăng nhập để chat với shop.');
	          return;
	        }

	        const sellerId = this.getAttribute('data-seller-id');
	        if (!sellerId) {
	          alert('Seller is not available.');
	          return;
	        }

	        try {
	          const body = new URLSearchParams();
	          body.append('sellerId', sellerId);

	          const productId = document.getElementById('productId')?.value;
	          if (productId) body.append('productId', productId);

	          const resp = await fetch('/chat/start/buyer-seller', {
	            method: 'POST',
	            headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
	            body: body.toString()
	          });

	          const data = await resp.json();
	          if (!data.success) {
	            alert(data.message || 'Cannot start chat');
	            return;
	          }

	          currentConversationId = data.data.conversationId;

	          showChat();
	          await loadProductCard();
	          await loadAllMessages();
	          startPolling();

	        } catch (e) {
	          console.error('Start chat error', e);
	          alert('Error starting chat');
	        }
	      });
	    });
	  }

	/* ========= Drag & drop ========= */
	const widgetDropZone = chatMessages;
	if (widgetDropZone) {
		['dragenter', 'dragover'].forEach(evt => {
			widgetDropZone.addEventListener(evt, (e) => {
				e.preventDefault(); e.stopPropagation();
				widgetDropZone.classList.add('is-dragover');
			});
		});
		['dragleave', 'drop'].forEach(evt => {
			widgetDropZone.addEventListener(evt, (e) => {
				e.preventDefault(); e.stopPropagation();
				widgetDropZone.classList.remove('is-dragover');
			});
		});
		widgetDropZone.addEventListener('drop', (e) => {
			const files = e.dataTransfer?.files;
			if (!files || files.length === 0) return;

			const f = files[0];
			const ok = f.type.startsWith('image/') || f.type.startsWith('video/');
			if (!ok) { alert('Chỉ hỗ trợ ảnh hoặc video.'); return; }

			setWidgetPendingFile(f);
		});
	}




	/* ========= Emoji Picker ========= */
	const EMOJIS = ["😀", "😁", "😂", "🤣", "😊", "😍", "😘", "😎",
		"🙂", "😉", "😇", "🥰", "🤔", "😴", "😭", "😡",
		"👍", "👎", "👏", "🙏", "💪", "🔥", "✨", "⭐",
		"❤️", "💔", "🎉", "🎁", "🎶", "📌", "📎", "✅"];

	function buildEmojiGrid() {
		if (!chatEmojiGrid) return;
		chatEmojiGrid.innerHTML = '';
		EMOJIS.forEach(e => {
			const b = document.createElement('div');
			b.className = 'chat-emoji-item';
			b.textContent = e;
			b.addEventListener('click', () => {
				insertAtCursor(chatInput, e);
				if (chatInput) chatInput.focus();
			});
			chatEmojiGrid.appendChild(b);
		});
	}

	function openEmoji() { if (chatEmojiPop) chatEmojiPop.classList.add('show'); }
	function closeEmoji() { if (chatEmojiPop) chatEmojiPop.classList.remove('show'); }
	function toggleEmoji() {
		if (!chatEmojiPop) return;
		chatEmojiPop.classList.contains('show') ? closeEmoji() : openEmoji();
	}

	function insertAtCursor(textarea, text) {
		if (!textarea) return;
		const start = textarea.selectionStart ?? textarea.value.length;
		const end = textarea.selectionEnd ?? textarea.value.length;
		const before = textarea.value.substring(0, start);
		const after = textarea.value.substring(end);
		textarea.value = before + text + after;
		const pos = start + text.length;
		textarea.setSelectionRange(pos, pos);
	}

	document.addEventListener('click', (e) => {
		const t = e.target;
		if (!chatEmojiPop || !chatEmojiBtn) return;
		const inPop = chatEmojiPop.contains(t);
		const onBtn = chatEmojiBtn.contains(t);
		if (!inPop && !onBtn) closeEmoji();
	});

	/* ========= Events ========= */
	chatWidget.addEventListener('click', (e) => {
		if (chatWidget.classList.contains('minimized')) {
			showChat();
			if (currentConversationId) startPolling();
		}
	});

	if (chatToggleBtn) {
		chatToggleBtn.addEventListener('click', (e) => {
			e.preventDefault();
			e.stopPropagation();

			if (chatWidget.classList.contains('minimized')) {
				showChat();
				if (currentConversationId) startPolling();
			} else {
				minimizeChat();
			}
		});
	}

	if (chatSendBtn) chatSendBtn.addEventListener('click', sendMessage);

	if (chatAttachBtn && chatFileInput) {
		chatAttachBtn.addEventListener('click', () => chatFileInput.click());
	}

	if (chatEmojiBtn) {
		chatEmojiBtn.addEventListener('click', (e) => {
			e.preventDefault();
			e.stopPropagation();
			toggleEmoji();
		});
	}

	if (chatInput) {
		chatInput.addEventListener('keydown', function(e) {
			if (e.key === 'Enter' && !e.shiftKey) {
				e.preventDefault();
				sendMessage();
			}
		});
	}

	if (chatConvSearch) {
		chatConvSearch.addEventListener('input', applyConvSearchFilter);
	}

	// init
	buildEmojiGrid();

	// chỉ load list nếu đã login
	if (currentUserId && Number(currentUserId) > 0) loadConversationList();

	bindChatButtons();
})();
