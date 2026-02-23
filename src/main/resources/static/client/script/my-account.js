$(document).ready(function() {
	// ===== Load Provinces =====
	function loadProvinces(selector) {
		$.ajax({
			url: "/api/ghn/provinces",
			method: "GET",
			dataType: "json",
			success: function(data) {
				if (typeof data === "string") {
					data = JSON.parse(data);
				}
				let provinces = Array.isArray(data) ? data : data.data || [];
				let $select = $(selector);
				$select.empty().append('<option value="">-- Select Province/City --</option>');
				provinces.forEach(p => {
					$select.append(`<option value="${p.ProvinceID}">${p.ProvinceName}</option>`);
				});
			}
		});
	}
	
	function makeSquare() {
		const square = document.createElement('div');
		square.className = 'media-square';

		const preview = document.createElement('div');
		preview.className = 'preview';
		preview.innerHTML = '<span>+</span>';

		const input = document.createElement('input');
		input.type = 'file';
		input.accept = 'image/*,video/*';
		input.style.display = 'none';

		const removeBtn = document.createElement('button');
		removeBtn.type = 'button';
		removeBtn.className = 'remove-btn';
		removeBtn.textContent = '×';

		square.addEventListener('click', (e) => {
			if (e.target === removeBtn) return;
			input.click();
		});

		input.addEventListener('change', () => {
			const file = input.files[0];
			if (!file) return;

			preview.innerHTML = '';
			if (file.type.startsWith('image/')) {
				const img = document.createElement('img');
				img.src = URL.createObjectURL(file);
				preview.appendChild(img);
			} else if (file.type.startsWith('video/')) {
				const vid = document.createElement('video');
				vid.src = URL.createObjectURL(file);
				vid.controls = true;
				preview.appendChild(vid);
			} else {
				preview.textContent = file.name;
			}
			square.classList.add('has-file');
		});

		removeBtn.addEventListener('click', (e) => {
			e.stopPropagation();
			input.value = '';
			preview.innerHTML = '<span>+</span>';
			square.classList.remove('has-file');
		});

		square.appendChild(preview);
		square.appendChild(input);
		square.appendChild(removeBtn);
		return square;
	}

	function resetSquares() {
		const container = document.getElementById('mediaContainer');
		if (!container) return;
		container.innerHTML = '';
		for (let i = 0; i < 4; i++) {
			container.appendChild(makeSquare());
		}
	}

	const modalEl = document.getElementById('refundModal');
	if (modalEl) {
		modalEl.addEventListener('show.bs.modal', resetSquares);
	}



	// ===== Load Districts =====
	function loadDistricts(provinceId, selector) {
		let $select = $(selector);
		$select.empty().append('<option value="">-- Select District --</option>').prop("disabled", true);
		if (!provinceId) return;

		$.ajax({
			url: "/api/ghn/districts",
			method: "POST",
			dataType: "json",
			data: { provinceId: provinceId },
			success: function(data) {
				if (typeof data === "string") {
					data = JSON.parse(data);
				}
				let districts = Array.isArray(data) ? data : data.data || [];
				$select.empty().append('<option value="">-- Select District --</option>');
				districts.forEach(d => {
					$select.append(`<option value="${d.DistrictID}">${d.DistrictName}</option>`);
				});
				$select.prop("disabled", false);

				// 🔥 báo cho editAddress biết district đã load
				$(document).trigger("districtsLoaded");
			}
		});
	}

	// ===== Load Wards =====
	function loadWards(districtId, selector) {
		let $select = $(selector);
		$select.empty().append('<option value="">-- Select Ward / Commune --</option>').prop("disabled", true);
		if (!districtId) return;

		$.ajax({
			url: "/api/ghn/wards",
			method: "POST",
			dataType: "json",
			data: { districtId: districtId },
			success: function(data) {
				if (typeof data === "string") {
					data = JSON.parse(data);
				}
				let wards = Array.isArray(data) ? data : data.data || [];
				$select.empty().append('<option value="">-- Select Ward/Commune --</option>');
				wards.forEach(w => {
					$select.append(`<option value="${w.WardCode}">${w.WardName}</option>`);
				});
				$select.prop("disabled", false);

				// 🔥 báo cho editAddress biết ward đã load
				$(document).trigger("wardsLoaded");
			}
		});
	}

	// ===== Khởi tạo =====
	loadProvinces("#provinceKho");

	// Khi chọn Province -> load Districts
	$("#provinceKho").change(function() {
		let provinceId = $(this).val();
		loadDistricts(provinceId, "#districtKho");
		$("#wardKho").empty()
			.append('<option value="">-- Select Ward / Commune --</option>')
			.prop("disabled", true);
	});

	// Khi chọn District -> load Wards
	$("#districtKho").change(function() {
		let districtId = $(this).val();
		loadWards(districtId, "#wardKho");
	});

	// ===== Save Address =====
	$("#saveAddressBtn").on("click", function(e) {
		e.preventDefault();

		const id = $("#addressId").val();  // lấy id (nếu có)
		const street = $("#street").val().trim();
		const phone = $("#phoneAddr").val().trim();
		const provVal = $("#provinceKho").val();
		const distVal = $("#districtKho").val();
		const wardVal = $("#wardKho").val();

		const provText = $("#provinceKho option:selected").text().trim();
		const distText = $("#districtKho option:selected").text().trim();
		const wardText = $("#wardKho option:selected").text().trim();
		const isDefault = $("#setDefault").is(":checked");

		const addressObj = {
			id: id || null,   // 👈 nếu có id thì update, không có thì add
			street: street,
			wardCode: wardVal,
			wardName: wardText,
			districtId: distVal,
			districtName: distText,
			provinceId: provVal,
			provinceName: provText,
			phone: phone,
			isDefault: isDefault
		};

		$("#addressesHidden").val(JSON.stringify(addressObj));
		$("#addressForm").submit();
	});



	   
	
});

function bindChatButtons() {
		const chatButtons = document.querySelectorAll('.btn-chat-now');
		chatButtons.forEach(btn => {
			btn.addEventListener('click', async function() {
				
				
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
	}
	function showChat() {
			chatWidget.classList.remove('hidden');
			chatWidget.classList.remove('minimized');
			if (chatToggleBtn) chatToggleBtn.textContent = '▾';

			// Lưu trạng thái widget (mở) vào localStorage
			localStorage.setItem('chatWidgetState', 'open');
		}
// ===== Edit Address =====
function editAddress(btn) {
	const id = $(btn).data("id");

	$.get("/account/address/" + id, function(addr) {
		$("#addressForm").attr("action", "/account/address/update");

		// set hidden id
		$("#addressId").val(addr.id);

		$("#phoneAddr").val(addr.phone);
		$("#street").val(addr.street);
		$("#provinceKho").val(addr.provinceId).trigger("change");

		$(document).one("districtsLoaded", function() {
			$("#districtKho").val(addr.districtId).trigger("change");
		});

		$(document).one("wardsLoaded", function() {
			$("#wardKho").val(addr.wardCode);
		});

		$("#setDefault").prop("checked", addr.isDefault);
		$("#addAddressModal").modal("show");
	});





}
// Hàm load dữ liệu
// Khi bấm nút "Yêu cầu hoàn tiền"
$(document).on("click", ".btn-refund", function() {
	let orderId = $(this).data("order-id");

	const $modal = $("#refundModal");
	$modal.find("ul#refundItemsList").empty();
	$modal.find("input[name=orderId]").val(orderId);
	$modal.find("input[name=orderCode]").val("#" + orderId);
	$modal.find("textarea[name=reason]").val("");

	$.get("/account/orders/detail/" + orderId, function(order) {
		if (!order) {
			alert("Unable to retrieve order information.");
			return;
		}

		// Append items
		order.items.forEach(item => {
			let li = $(`
                <li class="list-group-item d-flex justify-content-between align-items-center">
                    <div class="form-check me-2">
                        <input class="form-check-input refund-item-checkbox" type="checkbox" data-item-id="${item.orderItemId}">
                    </div>
                    <div class="d-flex align-items-center">
                        <img src="${item.productVariantImage == null ? '/images/no-image.png' : '/uploads/' + item.productVariantImage}" style="width:50px; height:50px; object-fit:cover" class="me-2"/>
                        <div>
                            <div>${item.productVariantName}</div>
                            <small>Số lượng: <input type="number" class="form-control refund-item-qty" min="1" max="${item.quantity}" value="${item.quantity}" style="width:70px; display:inline-block;"></small>
                        </div>
                    </div>
                    <span>₫${item.unitFinalPrice}</span>
                </li>
            `);
			$modal.find("#refundItemsList").append(li);
		});

		let modal = new bootstrap.Modal(document.getElementById('refundModal'));
		modal.show();

	}).fail(function() {
		alert("Error retrieving order information.");
	});
});


$(document).ready(function() {

	$(document).on("click", ".btn-pay", function() {
		let $btn = $(this);
		let orderId = $btn.data("order-id");

		// Disable nút để tránh spam
		$btn.prop("disabled", true).text("Redirecting...");

		// Gọi API tạo lại link thanh toán
		$.post("/checkout/continue", { orderId: orderId }, function(res) {
			if (res.paymentUrl) {
				window.location.href = res.paymentUrl;
			} else {

				Swal.fire({
					icon: 'error',
					title: 'Thất bại!',
					text: res.message || 'Unable to create payment link, please try again later.'
				});


				$btn.prop("disabled", false).text("Continue to checkout");
			}
		}).fail(function(res) {
			Swal.fire({
				icon: 'error',
				title: 'Error!',
				text: res.error || 'System error, please try again later'
			}).then(() => $btn.prop("disabled", false).text("Continue to payment"));


		});
	});

	// Hủy đơn
	$(document).on("click", ".btn-cancel", function() {
		let orderId = $(this).data("order-id");

		Swal.fire({
			title: `Cancel Order #${orderId}`,
			text: "Please enter a reason for canceling the order:",
			input: 'text',
			inputPlaceholder: 'Enter cancellation reason...',
			showCancelButton: true,
			confirmButtonText: 'Confirm Cancellation',
			cancelButtonText: 'Cancel',
			preConfirm: (reason) => {
				if (!reason || reason.trim() === '') {
					Swal.showValidationMessage('You must enter a reason for canceling the order!');
				}
				return reason;
			}
		}).then((result) => {
			if (result.isConfirmed) {
				const reason = result.value.trim();

				$.post("/checkout/cancel", { orderId: orderId, reason: reason }, function(res) {
					if (res.success) {
						Swal.fire({
							icon: 'success',
							title: 'Success!',
							text: res.message || 'The order has been canceled.'
						}).then(() => location.reload());
					} else {
						Swal.fire({
							icon: 'error',
							title: 'Failed!',
							text: res.message || 'Unable to cancel the order.'
						});
					}
				});
			}
		});
	});
	
	$(document).on("click", ".btn-show-more", function () {

	    console.log("vao");

	    const $btn = $(this);
	    const $orderCard = $btn.closest(".order-card-body");
	    const $collapsedItems = $orderCard.find(".collapsed-item");

	    const isExpanded = $btn.hasClass("expanded");

	    if (!isExpanded) {
	        // MỞ RỘNG
	        $collapsedItems.css("display", "flex");

	        $btn.addClass("expanded");
	        $btn.html(`
	            <i class="bi bi-chevron-up me-1"></i>
	            See less
	        `);
	    } else {
	        // THU GỌN
	        $collapsedItems.css("display", "none");

	        $btn.removeClass("expanded");
	        const hiddenCount = $collapsedItems.length;

	        $btn.html(`
	            <i class="bi bi-chevron-down me-1"></i>
	            See more ${hiddenCount} product
	        `);
	    }
	});


	// Mua lại
	$(document).on("click", ".btn-reorder", function() {
		let orderId = $(this).data("order-id");
		$.post("/checkout/reorder", { orderId: orderId }, function(res) {
			alert(res.message || "The product has been added back to the cart.");
			window.location.href = "/cart";
		});
	});

	const btnSubmit = document.getElementById("btnSubmitRefund");
	const refundForm = document.getElementById("refundForm");

	function disableButton(text) {
	    btnSubmit.disabled = true;
	    btnSubmit.textContent = text;
	}

	function enableButton(text = "Refund") {
	    btnSubmit.disabled = false;
	    btnSubmit.textContent = text;
	}

	btnSubmit.addEventListener("click", () => {

	    // Clear error messages
	    document
	        .querySelectorAll("#refundForm div[id^='error']")
	        .forEach(div => div.innerHTML = "");

	    const refundItems = [];
	    let hasError = false;

	    document.querySelectorAll(".refund-item-checkbox:checked").forEach(cb => {
	        const li = cb.closest("li");
	        const qtyInput = li.querySelector(".refund-item-qty");
	        const qty = parseInt(qtyInput.value, 10);
	        const maxQty = parseInt(qtyInput.max, 10);

	        if (qty <= 0 || qty > maxQty) {
	            alert("Invalid refund quantity for product: " + li.querySelector("div div").textContent);
	            hasError = true;
	            return;
	        }

	        refundItems.push({
	            itemId: cb.dataset.itemId,
	            quantity: qty
	        });
	    });

	    if (hasError) return;

	    if (refundItems.length === 0) {
	        alert("Select at least one product for a refund");
	        return;
	    }

	    const formData = new FormData(refundForm);
	    formData.append("items", JSON.stringify(refundItems));

	    // Validate files
	    for (const input of document.querySelectorAll("#mediaContainer input[type=file]")) {
	        if (!input.files[0]) continue;

	        const file = input.files[0];

	        if (file.type.startsWith("image/") && file.size > 5 * 1024 * 1024) {
	            alert("Image is too large (max 5MB): " + file.name);
	            return;
	        }

	        if (file.type.startsWith("video/") && file.size > 20 * 1024 * 1024) {
	            alert("Video is too large (max 20MB): " + file.name);
	            return;
	        }

	        formData.append("files", file);
	    }

	    disableButton("Redirecting...");

	    fetch("/refund/create", {
	        method: "POST",
	        body: formData
	    })
	        .then(res => res.json())
	        .then(data => {
	            if (data.success) {
	                Swal.fire({
	                    icon: "success",
	                    title: "Success!",
	                    text: data.message || "Refund request successful."
	                }).then(() => location.reload());

	                const modal = bootstrap.Modal.getInstance(
	                    document.getElementById("refundModal")
	                );
	                modal.hide();
	            } else {
	                if (data.errors) {
	                    for (const [field, message] of Object.entries(data.errors)) {
	                        const errorDiv = document.getElementById(
	                            "error" + field.charAt(0).toUpperCase() + field.slice(1)
	                        );
	                        if (errorDiv) {
	                            errorDiv.innerHTML = `<span class="text-danger">${message}</span>`;
	                        }
	                    }
	                } else {
	                    Swal.fire({
	                        icon: "error",
	                        title: "Error!",
	                        text: data.message || "Refund request failed."
	                    });
	                }
	                enableButton();
	            }
	        })
	        .catch(err => {
	            console.error("Upload error:", err);
	            alert("An error occurred while sending the request.");
	            enableButton();
	        });
	});


	// Đánh giá
	$(document).on("click", ".btn-review", function() {
		const orderId = $(this).data("order-id");
		const variantId = $(this).data("variant-id");

		const $modal = $("#reviewModal");
		const $body = $modal.find("#reviewModalContent");

		// Hiện loading trước
		$body.html('<div class="text-center py-4">Loading...</div>');

		// Gọi đúng route ReviewController
		$body.load('/review/create?orderId=' + encodeURIComponent(orderId)
			+ '&variantId=' + encodeURIComponent(variantId),
			function(response, status, xhr) {
				if (status === "error") {
					console.error("Load review form error:", xhr.status, xhr.responseText);
					$body.html("<div class='text-danger text-center py-4'>Unable to load the evaluation form.</div>");
					return;
				}
				// Khi load xong thì mở modal
				const modalInstance = new bootstrap.Modal(document.getElementById("reviewModal"));
				modalInstance.show();
			}
		);
	});


});


$(document).ready(function() {
	let currentRequest = null;

	// -----------------------------
	// Load Orders
	// -----------------------------
	function loadOrders($tabPane, append = false) {
		if (currentRequest) currentRequest.abort();

		let status = $tabPane.data("status");
		let page = $tabPane.data("page") || 0;

		currentRequest = $.ajax({
			url: "/account/orders/list",
			type: "GET",
			data: { status, page },
			beforeSend: function() {
				$tabPane.find(".loading, .loading-more").remove();
				$tabPane.html(!append
					? "<div class='text-center py-3 loading'>Loading...</div>"
					: $tabPane.html() + "<div class='text-center py-3 loading-more'>Loading more...</div>");
			},
			success: function(html) {
				$tabPane.find(".loading, .loading-more").remove();

				const $html = $(html);
				append ? $tabPane.append($html) : $tabPane.html($html);

				const hasMore = $html.data("has-more");

				if (!hasMore) {
					$tabPane.data("noMore", true);
				} else {
					document.getElementById('refunds').dataset.page = page + 1;
				}
			},
			error: function() {
				$tabPane.find(".loading, .loading-more").remove();
				$tabPane.append("<div class='text-danger text-center py-3'>Error loading orders</div>");
				currentRequest = null;
			}
		});
	}

	// -----------------------------
	// Load Refunds
	// -----------------------------
	function loadRefunds($container, page, append = false) {
		$.ajax({
			url: "/refund/list", // endpoint trả về HTML fragment table
			type: "GET",
			data: { page: page },
			beforeSend: function() {
				$container.find(".loading, .loading-more").remove();
				if (!append) {
					$container.html("<div class='text-center py-3'>Loading...</div>");
				} else {
					$container.append("<div class='text-center py-3 loading-more'>Loading more...</div>");
				}
			},
			success: function(html) {
				$container.find(".loading, .loading-more").remove();

				const $html = $(html);
				append ? $container.append($html) : $container.html($html);

				const $refunds = $html.find("#refunds");

				const hasMore = $refunds.data("has-more");

				if (!hasMore) {
					$container.data("noMore", true);
				} else {
					document.getElementById("refunds").dataset.page =
						parseInt($refunds.data("page"), 10) + 1;
				}
			},
			error: function(xhr) {
				console.error("Refund load error:", xhr.status, xhr.responseText);
				$container.find(".loading, .loading-more").remove();
				$container.html("<div class='text-danger text-center py-3'>Error loading refunds</div>");
			}
		});
	}

	// -----------------------------
	// Khi đổi tab chính Orders / Refund
	// -----------------------------
	$('#orderStatusTabs button[data-bs-toggle="tab"]').on("shown.bs.tab", function(e) {
		let target = $(e.target).data("bs-target");
		let $tabPane = $(target);

		$tabPane.data("page", 0);

		if ($tabPane.data("status") === "REFUND") {
			let $refundContainer = $("#refundListContainer");
			const page = parseInt(
				document.getElementById('refunds').dataset.page,
				10
			);
			loadRefunds($refundContainer, page, false);
		} else {
			loadOrders($tabPane, false);
		}
	});

	// -----------------------------
	// Infinite scroll Orders
	// -----------------------------
	$(".tab-content").on("scroll", ".orderTab", function() {
		let $tabPane = $(this);
		if (!$tabPane.hasClass("active") || $tabPane.data("noMore")) return;

		if ($tabPane.scrollTop() + $tabPane.innerHeight() >= this.scrollHeight - 50) {
			loadOrders($tabPane, true);
		}
	});

	// -----------------------------
	// Infinite scroll Refunds
	// -----------------------------
	$("#refundListContainer").on("scroll", function() {
		let $container = $(this);
		if ($container.data("noMore")) return;

		if ($container.scrollTop() + $container.innerHeight() >= this.scrollHeight - 50) {
			const page = parseInt(
				document.getElementById('refunds').dataset.page,
				10
			);
			loadRefunds($container, page, true);
		}
	});

	// -----------------------------
	// Load tab mặc định All Orders
	// -----------------------------
	loadOrders($("#all"), false);
});
/* ================= NOTIFICATION FILTER (AJAX) ================= */


