
document.addEventListener("DOMContentLoaded", () => {
    const accountTable = document.querySelector(".admin-table tbody");
    const searchInput = document.getElementById("accountSearch");
    const typeFilter = document.getElementById("accountType");
    const statusFilter = document.getElementById("accountStatus");

    // Run this script only on the Accounts page.
    if (!accountTable || !searchInput || !typeFilter || !statusFilter) {
        return;
    }

    const summaryCards = document.querySelectorAll(".stat-card h2");
    const sampleLabel = document.querySelector(".sample-label");

    let accounts = [];

    accountTable.addEventListener("click", event => {
        const button = event.target.closest(".table-action");
        if (!button) return;

        const accountNumber = button.dataset.account;
        if (!accountNumber) return;

        window.location.href =
            `account-details.html?accountNo=${encodeURIComponent(accountNumber)}`;
    });

    async function loadAccounts() {
        try {
            const response = await fetch("/api/accounts", {
                credentials: "same-origin"
            });

            if (response.status === 401) {
                window.location.replace("login.html");
                return;
            }

            if (!response.ok) {
                throw new Error("Unable to load accounts.");
            }

            accounts = await response.json();

            renderAccounts(accounts);
            updateStatistics(accounts);

            if (sampleLabel) {
                sampleLabel.textContent = "LIVE DATA";
            }

            console.log("Accounts loaded:", accounts.length);

        } catch (error) {
            console.error("Account loading error:", error);
            accountTable.innerHTML =
                '<tr><td colspan="7">Unable to load accounts.</td></tr>';
        }
    }

    function renderAccounts(data) {
        accountTable.innerHTML = "";

        if (data.length === 0) {
            accountTable.innerHTML =
                '<tr><td colspan="7">No matching accounts found.</td></tr>';
            return;
        }

        data.forEach(account => {
            const row = document.createElement("tr");

            const accountNumber = String(account.accountNo ?? "");
            const customerName = String(account.customerName ?? "");
            const accountType = String(account.accountType ?? "");
            const accountStatus = String(account.status ?? "UNKNOWN");

            row.innerHTML = `
                <td>${escapeHTML(accountNumber)}</td>
                <td>${escapeHTML(customerName)}</td>
                <td>${escapeHTML(accountType)}</td>
                <td>${formatCurrency(account.balance)}</td>
                <td>—</td>
                <td>
                    <span class="status ${
                accountStatus.toUpperCase() === "ACTIVE" ? "success" : "failed"
            }">${escapeHTML(accountStatus)}</span>
                </td>
                <td>
                    <button class="table-action"
                        data-account="${escapeHTML(accountNumber)}">View</button>
                </td>
            `;

            accountTable.appendChild(row);
        });
    }

    function updateStatistics(data) {
        const total = data.length;
        const active = data.filter(
            account => String(account.status).toUpperCase() === "ACTIVE"
        ).length;
        const inactive = total - active;

        if (summaryCards.length >= 3) {
            summaryCards[0].textContent = total;
            summaryCards[1].textContent = active;
            summaryCards[2].textContent = inactive;
        }
    }

    function filterAccounts() {
        const search = searchInput.value.trim().toLowerCase();
        const type = typeFilter.value.trim().toLowerCase();
        const status = statusFilter.value.trim().toLowerCase();

        const filtered = accounts.filter(account => {
            const matchesSearch =
                String(account.accountNo ?? "").toLowerCase().includes(search) ||
                String(account.customerName ?? "").toLowerCase().includes(search) ||
                String(account.email ?? "").toLowerCase().includes(search);

            const matchesType =
                !type ||
                String(account.accountType ?? "").toLowerCase() === type;

            const matchesStatus =
                !status ||
                String(account.status ?? "").toLowerCase() === status;

            return matchesSearch && matchesType && matchesStatus;
        });

        console.log("Filtered accounts:", filtered.length);

        renderAccounts(filtered);
        updateStatistics(filtered);
    }

    function formatCurrency(amount) {
        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR"
        }).format(Number(amount) || 0);
    }

    function escapeHTML(value) {
        return String(value ?? "").replace(/[&<>"']/g, char => ({
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        })[char]);
    }

    searchInput.addEventListener("input", filterAccounts);
    typeFilter.addEventListener("change", filterAccounts);
    statusFilter.addEventListener("change", filterAccounts);

    loadAccounts();
});
