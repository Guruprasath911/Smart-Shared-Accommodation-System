document.addEventListener('DOMContentLoaded', () => {
    console.log("Scripts initialized.");

    // --- Expense Table & Add Expense Logic ---
    if (document.getElementById('expenseTable')) {
        fetch('expense')
            .then(res => {
                if (res.status === 401) {
                    window.location.href = 'index.html';
                    return;
                }
                if (!res.ok) throw new Error(`HTTP ${res.status}`);
                return res.json();
            })
            .then(data => {
                // Check for backend error
                if (data.error) {
                    console.error('Backend Error:', data.error);
                    alert(`Error loading expenses: ${data.error}`);
                    document.getElementById('expenseTable').innerHTML =
                        `<p class="text-center text-danger">Error: ${data.error}</p>`;
                    return;
                }

                // Role-Based Visibility
                if (data.role !== 'Admin') {
                    const addForm = document.querySelector('form[action="expense"]').closest('.card');
                    if (addForm) addForm.style.display = 'none';
                }

                // Initialize Custom Split UI
                if (data.members) initCustomSplit(data.members);

                // Populate Categories
                const catSelect = document.getElementById('categorySelect');
                if (catSelect && data.categories) {
                    catSelect.innerHTML = '<option value="" disabled selected>Select Category</option>';
                    data.categories.forEach(cat => {
                        catSelect.innerHTML += `<option value="${cat.id}" data-icon="${cat.icon}">${cat.name}</option>`;
                    });
                    // Update hidden input when changed (backend specific requirement fallback)
                    catSelect.addEventListener('change', () => {
                        const selected = catSelect.options[catSelect.selectedIndex];
                        const nameInput = document.getElementById('categoryNameInput');
                        if (nameInput) nameInput.value = selected.text;
                    });
                }

                // Render Table
                const expenses = data.expenses || [];
                if (expenses.length === 0) {
                    document.getElementById('expenseTable').innerHTML =
                        '<p class="text-readable text-center py-3">No expenses recorded yet. Add your first expense above!</p>';
                } else {
                    let table = `<table class="table-styled">
                        <thead>
                            <tr>
                                <th>Description</th>
                                <th>Amount</th>
                                <th>Category</th>
                                <th>Type</th>
                                <th>Split</th>
                                <th>Actions</th>
                            </tr>
                        </thead>
                        <tbody>`;

                    expenses.forEach(exp => {
                        table += `<tr>
                            <td>
                                <div class="d-flex align-items-center">
                                    <div class="icon-square bg-dark border border-secondary text-white me-2" style="width: 32px; height: 32px; display: flex; align-items: center; justify-content: center; border-radius: 8px;">
                                        <i class="fas ${exp.categoryIcon || 'fa-receipt'}"></i>
                                    </div>
                                    <div>
                                        <div class="fw-bold text-white">${exp.description}</div>
                                        <small class="text-white-50" style="font-size: 0.75rem;"><i class="fas fa-user"></i> ${exp.payerName || 'User'}</small>
                                    </div>
                                </div>
                            </td>
                            <td class="text-white">₹ ${parseFloat(exp.amount).toFixed(2)}</td>
                            <td><span class="badge bg-secondary text-light">${exp.category || 'General'}</span></td>
                            <td class="text-white-50 small">${exp.type || 'One-time'}</td>
                            <td class="text-white-50 small">${exp.splitType || 'Equal'}</td>
                            <td>
                                <button class="btn btn-sm btn-outline-primary border-0" onclick="openCommentsModal(${exp.id})" title="View Comments">
                                    <i class="fas fa-comments"></i>
                                </button>
                            </td>
                        </tr>`;
                    });

                    table += '</tbody></table>';
                    document.getElementById('expenseTable').innerHTML = table;
                }
            })
            .catch(err => {
                console.error('Expense fetch error:', err);
                document.getElementById('expenseTable').innerHTML =
                    '<p class="text-center" style="color:#fca5a5;">Could not load expenses. Please login.</p>';
            });
    }

    function initCustomSplit(members) {
        const splitTypeSelect = document.querySelector('select[name="splitType"]');
        const customContainer = document.getElementById('customSplitContainer');
        const inputsContainer = document.getElementById('memberSplitInputs');
        const totalDisplay = document.getElementById('splitTotalDisplay');
        const amountInput = document.querySelector('input[name="amount"]');
        const form = document.querySelector('form[action="expense"]');
        const hiddenInput = document.getElementById('splitDetailsInput');

        // Radio buttons
        const radios = document.querySelectorAll('input[name="splitMethod"]');

        if (splitTypeSelect) {
            splitTypeSelect.addEventListener('change', () => {
                if (splitTypeSelect.value === 'Custom') {
                    customContainer.classList.remove('d-none');
                    renderInputs();
                } else {
                    customContainer.classList.add('d-none');
                }
            });
        }

        radios.forEach(r => r.addEventListener('change', renderInputs));
        if (amountInput) amountInput.addEventListener('input', updateTotal);

        function renderInputs() {
            const method = document.querySelector('input[name="splitMethod"]:checked').value;
            inputsContainer.innerHTML = '';

            // Remove default values; user enters them manually
            let initialValue = '';

            members.forEach(m => {
                const col = document.createElement('div');
                col.className = 'col-md-6';
                col.innerHTML = `
                    <label class="form-label small text-readable">${m.username} <span class="share-percent text-info small ms-1"></span></label>
                    <div class="input-group input-group-sm">
                        <span class="input-group-text">${method === 'Amount' ? '₹' : '%'}</span>
                        <input type="number" step="0.01" class="form-control split-input" 
                            data-userid="${m.id}" value="${initialValue}" placeholder="0">
                    </div>
                `;
                inputsContainer.appendChild(col);
            });

            // Re-attach listeners to new inputs
            document.querySelectorAll('.split-input').forEach(input => {
                input.addEventListener('input', updateTotal);
            });
            updateTotal();
        }

        function updateTotal() {
            const method = document.querySelector('input[name="splitMethod"]:checked').value;
            let currentTotal = 0;
            const inputs = document.querySelectorAll('.split-input');

            inputs.forEach(input => {
                currentTotal += parseFloat(input.value || 0);
            });

            if (method === 'Amount') {
                document.querySelectorAll('.share-percent').forEach(el => el.innerText = ''); // Clear percents
                const totalAmount = parseFloat(amountInput.value || 0);
                const diff = totalAmount - currentTotal;
                totalDisplay.innerText = `Total entered: ₹${currentTotal.toFixed(2)} (Remaining: ₹${diff.toFixed(2)})`;
                totalDisplay.className = Math.abs(diff) < 0.01 ? 'd-block mt-2 text-success' : 'd-block mt-2 text-danger';
            } else {
                // Ratio Mode (Percentage)
                // Remove decimals if it's an integer
                const displayTotal = Number.isInteger(currentTotal) ? currentTotal : currentTotal.toFixed(2).replace(/\.00$/, '');

                totalDisplay.innerText = `Total: ${displayTotal}%`;
                totalDisplay.className = Math.abs(currentTotal - 100) < 0.1 ? 'd-block mt-2 text-success' : 'd-block mt-2 text-warning';

                document.querySelectorAll('.share-percent').forEach(el => el.innerText = '');
            }
        }

        if (form) {
            form.addEventListener('submit', (e) => {
                if (splitTypeSelect.value === 'Custom') {
                    e.preventDefault();
                    const method = document.querySelector('input[name="splitMethod"]:checked').value;
                    const totalAmount = parseFloat(amountInput.value || 0);
                    const inputs = document.querySelectorAll('.split-input');
                    let splitData = {};
                    let inputTotal = 0;

                    inputs.forEach(input => {
                        const val = parseFloat(input.value || 0);
                        inputTotal += val;
                        splitData[input.dataset.userid] = val;
                    });

                    if (method === 'Ratio') {
                        // Validate it sums to roughly 100
                        if (Math.abs(inputTotal - 100) > 0.5) {
                            alert(`Percentages must sum to 100%. Currently: ${inputTotal.toFixed(1)}%`);
                            return;
                        }
                        // Convert percentage to absolute amounts
                        for (let userId in splitData) {
                            splitData[userId] = (splitData[userId] / inputTotal) * totalAmount;
                        }
                    } else {
                        // Validation for Amount
                        if (Math.abs(inputTotal - totalAmount) > 0.1) {
                            alert(`Split amounts must match the total expense amount (₹${totalAmount}). Currently: ₹${inputTotal}`);
                            return;
                        }
                    }

                    hiddenInput.value = JSON.stringify(splitData);
                    form.submit();
                }
            });
        }
    }

    // --- Settlement Logic ---
    if (document.getElementById('memberView')) {
        fetch('settlement')
            .then(res => {
                if (!res.ok) throw new Error(`HTTP ${res.status}`);
                return res.json();
            })
            .then(data => {
                document.getElementById('loading').classList.add('d-none');

                if (data.role === 'Admin') {
                    document.getElementById('ownerView').classList.remove('d-none');
                    renderOwnerView(data);
                } else {
                    document.getElementById('memberView').classList.remove('d-none');
                    renderMemberView(data);
                }
            })
            .catch(err => {
                console.error('Settlement fetch error:', err);
                document.getElementById('loading').innerHTML = '<p class="text-danger">Error loading settlements.</p>';
            });
    }

    function renderMemberView(data) {
        const list = document.getElementById('myDuesList');
        if (!data.myDues || data.myDues.length === 0) {
            list.innerHTML = '<p class="text-readable">You are all settled up! 🎉</p>';
            return;
        }

        const today = new Date();
        const lastDay = new Date(today.getFullYear(), today.getMonth() + 1, 0);
        const dueDate = lastDay.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

        let html = '<ul class="list-group list-group-flush">';
        data.myDues.forEach(s => {
            html += `<li class="list-group-item d-flex justify-content-between align-items-center" style="background-color: rgba(20, 18, 50, 0.6) !important; color: #e0e0f0 !important; border-color: rgba(120, 130, 255, 0.15) !important;">
                <div>
                    <span>You owe <strong>${s.creditorName}</strong></span><br>
                    <small class="text-white-50" style="font-size: 0.8rem;">Due: ${dueDate}</small>
                </div>
                <div>
                    <button class="btn btn-sm btn-outline-info me-2" onclick="viewSettlementDetails(${s.creditorId}, null, '${s.creditorName}', ${s.creditorId}, ${s.amount})">View Charges</button>
                    <button class="btn btn-sm btn-success me-2" onclick="openPaymentModal('${s.creditorName}', ${s.amount})">Pay Now</button>
                    <span class="badge bg-danger rounded-pill">₹ ${s.amount.toFixed(2)}</span>
                </div>
            </li>`;
        });
        html += '</ul>';
        list.innerHTML = html;
    }

    function renderOwnerView(data) {
        // Extract the admin (creditor) userId from allSettlements data
        // The admin is the creditor in the settlements — grab the first creditorId
        let adminId = null;
        if (data.allSettlements && data.allSettlements.length > 0) {
            adminId = data.allSettlements[0].creditorId;
        }

        // Payment Approvals (Dues)
        const approvalList = document.getElementById('paymentApprovals');
        if (!data.dues || data.dues.length === 0) {
            approvalList.innerHTML = '<p class="text-readable">No pending payments from members.</p>';
        } else {
            const today = new Date();
            const lastDay = new Date(today.getFullYear(), today.getMonth() + 1, 0);
            const dueDate = lastDay.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

            let html = '<ul class="list-group mb-3">';
            data.dues.forEach(d => {
                html += `<li class="list-group-item d-flex justify-content-between align-items-center" style="background-color: rgba(20, 18, 50, 0.6) !important; color: #e0e0f0 !important; border-color: rgba(120, 130, 255, 0.15) !important;">
                    <div>
                        <strong>${d.username}</strong> owes <br>
                        <small class="text-white-50" style="font-size: 0.8rem;">Due: ${dueDate}</small>
                    </div>
                    <div>
                    <div>
                        <button class="btn btn-sm btn-outline-info me-2" onclick="viewSettlementDetails(${d.userId}, ${adminId}, '${d.username}', ${adminId}, ${d.amount})">Details</button>
                        <span class="badge bg-warning text-dark me-2">₹ ${d.amount.toFixed(2)}</span>
                        <button class="btn btn-sm btn-success" onclick="openApproveModal(${d.userId}, ${d.amount}, '${d.username}')">Approve</button>
                    </div>
                </li>`;
            });
            html += '</ul>';
            approvalList.innerHTML = html;
        }

        // All Settlements
        const allList = document.getElementById('allSettlementsList');
        if (!data.allSettlements || data.allSettlements.length === 0) {
            allList.innerHTML = '<p class="text-readable">No settlements required.</p>';
        } else {
            let html = '<ul class="list-group list-group-flush">';
            data.allSettlements.forEach(s => {
                html += `<li class="list-group-item" style="background-color: rgba(20, 18, 50, 0.6) !important; color: #e0e0f0 !important; border-color: rgba(120, 130, 255, 0.15) !important;">
                    <div class="d-flex justify-content-between align-items-center w-100">
                        <span><strong>${s.debtorName}</strong> pays <strong>${s.creditorName}</strong>: ₹ ${s.amount.toFixed(2)}</span>
                        <button class="btn btn-sm btn-outline-secondary" onclick="viewSettlementDetails(${s.debtorId}, ${s.creditorId}, '${s.creditorName}', ${s.creditorId}, ${s.amount})">Details</button>
                    </div>
                </li>`;
            });
            html += '</ul>';
            allList.innerHTML = html;
        }
    }

    // Modal & Notification Logic
    let pendingPayment = null;
    const paymentModalEl = document.getElementById('paymentModal');
    let paymentModal;
    if (paymentModalEl) {
        paymentModal = new bootstrap.Modal(paymentModalEl);
    }
    const toastEl = document.getElementById('liveToast');
    let toast;
    if (toastEl) {
        toast = new bootstrap.Toast(toastEl);
    }

    window.openApproveModal = function (userId, amount, username) {
        pendingPayment = { userId, amount };
        document.getElementById('paymentModalText').innerHTML = `Approve payment of <strong>₹${amount.toFixed(2)}</strong> from <strong>${username}</strong>?`;
        if (paymentModal) paymentModal.show();
    };

    if (document.getElementById('confirmPaymentBtn')) {
        document.getElementById('confirmPaymentBtn').addEventListener('click', () => {
            if (!pendingPayment) return;

            const btn = document.getElementById('confirmPaymentBtn');
            btn.disabled = true;
            btn.innerText = 'Processing...';

            fetch('settlement', {
                method: 'POST',
                headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                body: `action=approve_payment&payerId=${pendingPayment.userId}&amount=${pendingPayment.amount}`
            })
                .then(res => {
                    if (res.ok) {
                        if (paymentModal) paymentModal.hide();
                        showToast('Payment approved successfully! Balance updated.', 'success');
                        setTimeout(() => location.reload(), 1500);
                    } else {
                        if (paymentModal) paymentModal.hide();
                        showToast('Failed to approve payment. Please try again.', 'error');
                    }
                })
                .catch(err => {
                    console.error(err);
                    if (paymentModal) paymentModal.hide();
                    showToast('Network error occurred.', 'error');
                })
                .finally(() => {
                    btn.disabled = false;
                    btn.innerText = 'Approve Payment';
                    pendingPayment = null;
                });
        });
    }

    function showToast(message, type) {
        if (!toast) return;
        document.getElementById('toastMessage').innerText = message;
        const header = toastEl.querySelector('.toast-header');
        if (type === 'success') {
            header.className = 'toast-header bg-success text-white';
        } else {
            header.className = 'toast-header bg-danger text-white';
        }
        toast.show();
    }

    // Modal Logic
    // Move initialization into the function or ensure global scope is clean.
    // To match existing pattern:

    // viewDebtorDetails: called from Manage Payments Details button (Admin view)
    // Fetches expenses from expense endpoint and filters to show only those relevant to the debtor
    window.viewDebtorDetails = function (debtorUserId, debtorName, dueAmount) {
        let detailsModalEl = document.getElementById('settlementDetailsModal');
        let detailsModal = bootstrap.Modal.getInstance(detailsModalEl);
        if (!detailsModal) {
            detailsModal = new bootstrap.Modal(detailsModalEl);
        }

        const modalTitle = detailsModalEl.querySelector('.modal-title');
        if (modalTitle) {
            modalTitle.innerText = `Expenses for ${debtorName} (Owes: ₹${dueAmount.toFixed(2)})`;
        }

        const thead = detailsModalEl.querySelector('thead tr');
        if (thead) {
            thead.innerHTML = `
                <th>Date</th>
                <th>Expense</th>
                <th>Amount</th>
                <th>${debtorName}'s Share</th>
                <th>Type</th>
             `;
        }

        const tbody = document.getElementById('settlementDetailsBody');
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">Loading...</td></tr>';
        detailsModal.show();

        // Fetch all expenses from the expense endpoint
        fetch('expense')
            .then(res => res.json())
            .then(data => {
                const expenses = data.expenses || [];
                const members = data.members || [];
                const roomSize = members.length || 1;

                // Filter: show only expenses where the debtor has a share but was NOT the payer
                let filtered = [];
                expenses.forEach(exp => {
                    if (exp.payerId === debtorUserId) return; // Skip expenses paid by the debtor

                    let share = 0;
                    let isRelevant = false;

                    if (exp.splitType === 'Equal') {
                        share = parseFloat(exp.amount) / roomSize;
                        isRelevant = true;
                    } else if (exp.splitType === 'Custom' && exp.splitDetails) {
                        try {
                            const details = typeof exp.splitDetails === 'string' ? JSON.parse(exp.splitDetails) : exp.splitDetails;
                            if (details[debtorUserId] !== undefined) {
                                share = parseFloat(details[debtorUserId]);
                                isRelevant = true;
                            }
                        } catch (e) { /* ignore parse error */ }
                    }

                    if (isRelevant && share > 0) {
                        filtered.push({
                            date: exp.date || '',
                            description: exp.description,
                            amount: parseFloat(exp.amount),
                            share: share,
                            type: exp.splitType || 'Equal'
                        });
                    }
                });

                if (filtered.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" class="text-center">No charges found for this member.</td></tr>';
                } else {
                    tbody.innerHTML = filtered.map(d => `
                        <tr>
                            <td>${d.date}</td>
                            <td>${d.description}</td>
                            <td>₹ ${d.amount.toFixed(2)}</td>
                            <td class="text-info">₹ ${d.share.toFixed(2)}</td>
                            <td>${d.type}</td>
                        </tr>
                    `).join('');
                }
            })
            .catch(err => {
                console.error(err);
                tbody.innerHTML = '<tr><td colspan="5" class="text-center text-danger">Error loading details.</td></tr>';
            });
    };

    // viewSettlementDetails: used by Settlement Plan Details buttons and member View Charges
    window.viewSettlementDetails = function (otherUserId, creditorId, payerName, filterPayerId, dueAmount) {
        let detailsModalEl = document.getElementById('settlementDetailsModal');
        let detailsModal = bootstrap.Modal.getInstance(detailsModalEl);

        if (!detailsModal) {
            detailsModal = new bootstrap.Modal(detailsModalEl);
        }

        const modalTitle = detailsModalEl.querySelector('.modal-title');
        if (modalTitle) {
            if (payerName) {
                modalTitle.innerText = `Charges by ${payerName}` + (dueAmount ? ` (Total: ₹${dueAmount})` : '');
            } else {
                modalTitle.innerText = "Shared Expense History";
            }
        }

        // Update Table Header to show 'My Share'
        const thead = detailsModalEl.querySelector('thead tr');
        if (thead) {
            thead.innerHTML = `
                <th>Date</th>
                <th>Expense</th>
                <th>Amount</th>
                <th>Your Share</th>
                <th>Type</th>
             `;
        }

        const tbody = document.getElementById('settlementDetailsBody');
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">Loading...</td></tr>';
        detailsModal.show();

        let url = `settlement?action=details&otherUserId=${otherUserId}`;

        if (creditorId) {
            url += `&debtorId=${otherUserId}&creditorId=${creditorId}`;
        }

        if (filterPayerId) {
            url += `&payerId=${filterPayerId}`;
        }

        if (dueAmount) {
            url += `&amount=${dueAmount}`;
        }

        fetch(url)
            .then(res => res.json())
            .then(data => {
                if (!data || data.length === 0) {
                    tbody.innerHTML = '<tr><td colspan="5" class="text-center">No recent charges found.</td></tr>';
                } else {
                    tbody.innerHTML = data.map(d => `
                        <tr>
                            <td>${d.date}</td>
                            <td>${d.description}</td>
                            <td>₹ ${d.amount.toFixed(2)}</td>
                            <td class="text-info">₹ ${(d.myShare || 0).toFixed(2)}</td>
                            <td>${d.type}</td>
                        </tr>
                    `).join('');
                }
            })
            .catch(err => {
                console.error(err);
                tbody.innerHTML = '<tr><td colspan="5" class="text-center text-danger">Error loading details.</td></tr>';
            });
    };


    // --- Analytics Charts ---
    if (document.getElementById('currentMonthChart')) {
        // Initial Load (Current & Previous)
        fetch('analytics')
            .then(res => {
                if (!res.ok) throw new Error(`HTTP ${res.status}`);
                return res.json();
            })
            .then(data => {
                if (data.currentMonthName) document.getElementById('currentMonthName').innerText = data.currentMonthName;
                if (data.previousMonthName) document.getElementById('prevMonthName').innerText = data.previousMonthName;

                renderChart('currentMonthChart', data.currentMonth);
                renderChart('prevMonthChart', data.previousMonth);
            })
            .catch(err => {
                console.error('Analytics fetch error:', err);
                const errHtml = `<p class="text-danger text-center py-3">Failed to load data: ${err.message}</p>`;
                const cChart = document.getElementById('currentMonthChart');
                const pChart = document.getElementById('prevMonthChart');
                if (cChart) cChart.parentElement.innerHTML = errHtml;
                if (pChart) pChart.parentElement.innerHTML = errHtml;
            });

        // History Load Logic
        const historyBtn = document.getElementById('loadHistoryBtn');
        if (historyBtn) {
            historyBtn.addEventListener('click', () => {
                const month = document.getElementById('historyMonth').value;
                const year = document.getElementById('historyYear').value;
                const canvas = document.getElementById('historyChart');
                const noDataMsg = document.getElementById('historyNoData');

                // Clear previous chart if exists
                if (typeof Chart !== 'undefined') {
                    const existingChart = Chart.getChart(canvas);
                    if (existingChart) existingChart.destroy();
                }

                canvas.style.display = 'none';
                noDataMsg.classList.add('d-none');
                historyBtn.disabled = true;
                historyBtn.innerText = 'Loading...';

                fetch(`analytics?month=${month}&year=${year}`)
                    .then(res => {
                        if (!res.ok) throw new Error(`HTTP ${res.status}`);
                        return res.json();
                    })
                    .then(data => {
                        // Robust check for empty data
                        let isEmpty = false;
                        if (!data.historyData) isEmpty = true;
                        else if (Array.isArray(data.historyData) && data.historyData.length === 0) isEmpty = true;
                        else if (typeof data.historyData === 'object' && Object.keys(data.historyData).length === 0) isEmpty = true;

                        if (isEmpty) {
                            noDataMsg.classList.remove('d-none');
                            canvas.style.display = 'none';
                        } else {
                            noDataMsg.classList.add('d-none');
                            canvas.style.display = 'block';
                            renderChart('historyChart', data.historyData);
                        }
                    })
                    .catch(err => {
                        console.error('History fetch error:', err);
                        const errHtml = `<p class="text-danger text-center py-3">Failed to load history: ${err.message}</p>`;
                        canvas.parentElement.innerHTML = errHtml;
                    })
                    .finally(() => {
                        historyBtn.disabled = false;
                        historyBtn.innerText = 'Load Data';
                    });
            });
        }
    }

    function renderChart(canvasId, data) {
        if (typeof Chart === 'undefined') {
            console.error('Chart.js not loaded');
            const ctx = document.getElementById(canvasId);
            if (ctx) {
                ctx.parentElement.innerHTML = '<p class="text-danger text-center py-3">Error: Chart.js library not loaded. Internet required.</p>';
            }
            return;
        }

        const ctx = document.getElementById(canvasId);
        if (!ctx) return;

        // If data is empty/null, show message
        if (!data || Object.keys(data).length === 0) {
            if (canvasId !== 'historyChart') { // For main charts, we show text if empty
                ctx.parentElement.innerHTML = '<p class="text-readable text-center py-3">No expenses recorded.</p>';
            }
            return;
        }

        const labels = Object.keys(data);
        const values = Object.values(data);
        const colors = [
            '#6366f1', '#8b5cf6', '#a78bfa',
            '#c4b5fd', '#10b981', '#f59e0b',
            '#ef4444', '#ec4899', '#14b8a6'
        ];

        // Calculate Total
        const totalAmount = values.reduce((a, b) => a + parseFloat(b || 0), 0);
        let totalContainerId = '';
        if (canvasId === 'currentMonthChart') totalContainerId = 'currentMonthTotal';
        else if (canvasId === 'prevMonthChart') totalContainerId = 'prevMonthTotal';
        else if (canvasId === 'historyChart') totalContainerId = 'historyTotal';

        if (totalContainerId) {
            const container = document.getElementById(totalContainerId);
            if (container) {
                container.innerText = `Total: ₹ ${totalAmount.toFixed(2)}`;
            }
        }

        try {
            // Destroy existing chart if any (important for history reload)
            const existingChart = Chart.getChart(ctx);
            if (existingChart) existingChart.destroy();

            const chartInstance = new Chart(ctx, {
                type: 'doughnut',
                data: {
                    labels: labels,
                    datasets: [{
                        data: values,
                        backgroundColor: colors.slice(0, labels.length),
                        borderWidth: 0,
                        hoverOffset: 8
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: {
                        legend: {
                            position: 'bottom',
                            labels: {
                                color: '#c0c4e0',
                                font: { family: 'Poppins', size: 12 },
                                padding: 15
                            }
                        }
                    }
                }
            });
        } catch (error) {
            console.error(`Error creating chart ${canvasId}:`, error);
            ctx.parentElement.innerHTML = `<p class="text-danger text-center py-3">Chart Error: ${error.message}</p>`;
        }
    }
});

// --- Comment Logic ---
// Initialize Modal and Listeners
document.addEventListener('DOMContentLoaded', () => {
    const commentsModalEl = document.getElementById('commentsModal');
    if (commentsModalEl) {
        window.commentsModal = new bootstrap.Modal(commentsModalEl);
        document.getElementById('sendCommentBtn').addEventListener('click', postComment);
        document.getElementById('newCommentInput').addEventListener('keypress', (e) => {
            if (e.key === 'Enter') postComment();
        });
    }
});

window.openCommentsModal = function (expenseId) {
    document.getElementById('currentExpenseId').value = expenseId;
    loadComments(expenseId);
    if (window.commentsModal) window.commentsModal.show();
};

function loadComments(expenseId) {
    const list = document.getElementById('commentsList');
    list.innerHTML = '<p class="text-center text-white-50 small">Loading comments...</p>';

    fetch(`comment?expenseId=${expenseId}`)
        .then(res => res.json())
        .then(data => {
            if (!data || data.length === 0) {
                list.innerHTML = '<p class="text-center text-white-50 small py-3">No comments yet.</p>';
            } else {
                list.innerHTML = data.map(c => `
                    <div class="mb-2 p-2 rounded border border-secondary bg-dark">
                        <div class="d-flex justify-content-between">
                            <strong class="small text-white">${c.username}</strong>
                            <small class="text-muted" style="font-size: 0.7em;">${new Date(c.createdAt).toLocaleString()}</small>
                        </div>
                        <p class="mb-0 text-white-50 small">${c.message}</p>
                    </div>
                `).join('');
                list.scrollTop = list.scrollHeight;
            }
        })
        .catch(console.error);
}

function postComment() {
    const expenseId = document.getElementById('currentExpenseId').value;
    const input = document.getElementById('newCommentInput');
    const message = input.value.trim();
    if (!message) return;

    fetch('comment', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: `expenseId=${expenseId}&message=${encodeURIComponent(message)}`
    })
        .then(res => {
            if (res.ok) {
                input.value = '';
                loadComments(expenseId);
            } else {
                res.text().then(text => alert('Failed to post comment: ' + text));
            }
        })
        .catch(err => {
            console.error('Comment post error:', err);
            alert('Error posting comment: ' + err.message);
        });
}

// Payment Modal Logic
window.openPaymentModal = function (creditorName, amount) {
    const modalEl = document.getElementById('paymentOptionsModal');
    if (modalEl) {
        document.getElementById('payToName').innerText = creditorName;
        document.getElementById('payAmount').innerText = '₹ ' + amount.toFixed(2);
        new bootstrap.Modal(modalEl).show();
    }
};