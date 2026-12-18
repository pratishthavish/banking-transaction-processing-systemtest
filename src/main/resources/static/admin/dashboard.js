
document.addEventListener("DOMContentLoaded", async () => {
    const recentTransactions = document.getElementById("recentTransactions");

    try {
        // Load account data.
        const accountsResponse = await fetch("/api/accounts", {
            credentials: "same-origin"
        });

        if (accountsResponse.status === 401) {
            window.location.replace("login.html");
            return;
        }

        if (!accountsResponse.ok) {
            throw new Error("Unable to retrieve accounts.");
        }

        const accounts = await accountsResponse.json();

        const customerCount = new Set(
            accounts.map(account => account.email?.toLowerCase()).filter(Boolean)
        ).size;

        // Load overall transaction summary.
        const summaryResponse = await fetch("/api/admin/transaction-summary", {
            credentials: "same-origin"
        });

        if (summaryResponse.status === 401) {
            window.location.replace("login.html");
            return;
        }

        if (!summaryResponse.ok) {
            throw new Error("Unable to retrieve transaction summary.");
        }

        const summary = await summaryResponse.json();

        // Load the 10 most recent transactions.
        const transactionsResponse = await fetch("/api/admin/recent-transactions", {
            credentials: "same-origin"
        });

        if (transactionsResponse.status === 401) {
            window.location.replace("login.html");
            return;
        }

        if (!transactionsResponse.ok) {
            throw new Error("Unable to retrieve recent transactions.");
        }

        const transactions = await transactionsResponse.json();

        updateOverview(accounts.length, customerCount, summary);
        renderRecentTransactions(transactions.slice(0, 5));

    } catch (error) {
        console.error("Dashboard loading error:", error);

        recentTransactions.innerHTML =
            '<tr><td colspan="5">Unable to load dashboard data.</td></tr>';
    }

    function updateOverview(accountCount, customerCount, summary) {
        const failedCount =
            Number(summary.failedTransactions || 0) +
            Number(summary.rejectedTransactions || 0);

        document.getElementById("totalCustomers").textContent = customerCount;
        document.getElementById("totalAccounts").textContent = accountCount;
        document.getElementById("totalTransactions").textContent =
            Number(summary.totalTransactions || 0);
        document.getElementById("failedTransactions").textContent = failedCount;
    }

    function renderRecentTransactions(transactions) {
        recentTransactions.innerHTML = "";

        if (!transactions.length) {
            recentTransactions.innerHTML =
                '<tr><td colspan="5">No transactions found.</td></tr>';
            return;
        }

        transactions.forEach(transaction => {
            const row = document.createElement("tr");

            row.innerHTML = `
<td>${escapeHTML(transaction.id)}</td>
<td>${escapeHTML(transaction.accountNumber)}</td>
<td>${escapeHTML(transaction.type)}</td>
<td>${formatCurrency(transaction.amount)}</td>
<td><span class="status ${getStatusClass(transaction.status)}">${escapeHTML(transaction.status)}</span></td>
    `;

            recentTransactions.appendChild(row);
        });
    }

    function getStatusClass(status) {
        if (status === "SUCCESS") return "success";
        if (status === "FAILED" || status === "REJECTED") return "failed";
        return "";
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
});
