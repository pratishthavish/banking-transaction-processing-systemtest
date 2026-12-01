
document.addEventListener("DOMContentLoaded", async () => {
    const accountDetails = document.getElementById("accountDetails");
    const transactionHistory = document.getElementById("transactionHistory");

    const params = new URLSearchParams(window.location.search);
    const accountNumber = params.get("accountNo");

    if (!accountNumber) {
        accountDetails.innerHTML = "<p>Account number is missing.</p>";
        transactionHistory.innerHTML = "";
        return;
    }

    try {
        const [accountsResponse, transactionsResponse] = await Promise.all([
            fetch("/api/accounts"),
            fetch(`/api/accounts/${encodeURIComponent(accountNumber)}/transactions`)
        ]);

        if (!accountsResponse.ok || !transactionsResponse.ok) {
            throw new Error("Unable to retrieve account information.");
        }

        const accounts = await accountsResponse.json();
        const transactions = await transactionsResponse.json();

        const account = accounts.find(item => item.accountNo === accountNumber);

        if (!account) {
            accountDetails.innerHTML = "<p>Account not found.</p>";
            transactionHistory.innerHTML = "";
            return;
        }

        accountDetails.innerHTML = `
            <div class="customer-summary">
                <div class="stat-card">
                    <p>Customer Name</p>
                    <h2>${escapeHTML(account.customerName)}</h2>
                </div>
                <div class="stat-card">
                    <p>Account Number</p>
                    <h2>${escapeHTML(account.accountNo)}</h2>
                </div>
                <div class="stat-card">
                    <p>Account Balance</p>
                    <h2>${formatCurrency(account.balance)}</h2>
                </div>
            </div>
            <div class="account-info">
                <p><strong>Email:</strong> ${escapeHTML(account.email)}</p>
                <p><strong>Account Type:</strong> ${escapeHTML(account.accountType)}</p>
                <p><strong>Status:</strong> ${escapeHTML(account.status)}</p>
            </div>
        `;

        renderTransactions(transactions);
    } catch (error) {
        console.error("Account details error:", error);
        accountDetails.innerHTML = "<p>Unable to load account details.</p>";
        transactionHistory.innerHTML = '<tr><td colspan="6">Unable to load transaction history.</td></tr>';
    }

    transactionHistory.addEventListener("click", event => {
        const button = event.target.closest(".table-action");
        if (!button) return;

        const transactionId = button.dataset.transaction;
        if (!transactionId) return;

        window.location.href = `transaction-details.html?id=${encodeURIComponent(transactionId)}&accountNo=${encodeURIComponent(accountNumber)}`;
    });

    function renderTransactions(transactions) {
        transactionHistory.innerHTML = "";

        if (!transactions.length) {
            transactionHistory.innerHTML = '<tr><td colspan="6">No transactions found.</td></tr>';
            return;
        }

        transactions.forEach(transaction => {
            const row = document.createElement("tr");
            row.innerHTML = `
                <td>${escapeHTML(transaction.id)}</td>
                <td>${escapeHTML(transaction.type)}</td>
                <td>${formatCurrency(transaction.amount)}</td>
                <td>${escapeHTML(transaction.status)}</td>
                <td>${formatDate(transaction.timestamp)}</td>
                <td><button class="table-action" data-transaction="${escapeHTML(transaction.id)}">View</button></td>
            `;
            transactionHistory.appendChild(row);
        });
    }

    function formatCurrency(amount) {
        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR"
        }).format(Number(amount) || 0);
    }

    function formatDate(value) {
        if (!value) return "—";
        const date = new Date(value);
        return Number.isNaN(date.getTime()) ? escapeHTML(value) : date.toLocaleString("en-IN");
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
});
