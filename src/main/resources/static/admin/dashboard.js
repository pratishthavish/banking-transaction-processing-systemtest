
document.addEventListener("DOMContentLoaded", async () => {
    const recentTransactions = document.getElementById("recentTransactions");

    try {
        const accountsResponse = await fetch("/api/accounts");

        if (!accountsResponse.ok) {
            throw new Error("Unable to retrieve accounts.");
        }

        const accounts = await accountsResponse.json();

        const customerCount = new Set(
            accounts.map(account => account.email?.toLowerCase()).filter(Boolean)
        ).size;

        const transactionResponses = await Promise.all(
            accounts.map(account =>
                fetch(`/api/accounts/${encodeURIComponent(account.accountNo)}/transactions`)
            )
        );

        if (transactionResponses.some(response => !response.ok)) {
            throw new Error("Unable to retrieve transactions.");
        }

        const transactionLists = await Promise.all(
            transactionResponses.map(response => response.json())
        );

        const transactionsMap = new Map();

        transactionLists.flat().forEach(transaction => {
            transactionsMap.set(transaction.id, transaction);
        });

        const transactions = Array.from(transactionsMap.values());

        transactions.sort((a, b) =>
            new Date(b.timestamp) - new Date(a.timestamp)
        );

        updateOverview(accounts.length, customerCount, transactions);
        updateActivity(transactions);
        renderRecentTransactions(transactions.slice(0, 5));

    } catch (error) {
        console.error("Dashboard loading error:", error);
        recentTransactions.innerHTML =
            '<tr><td colspan="5">Unable to load recent transactions.</td></tr>';
    }

    function updateOverview(accountCount, customerCount, transactions) {
        const failedCount = transactions.filter(
            transaction => transaction.status === "FAILED" ||
                transaction.status === "REJECTED"
        ).length;

        document.getElementById("totalCustomers").textContent = customerCount;
        document.getElementById("totalAccounts").textContent = accountCount;
        document.getElementById("totalTransactions").textContent = transactions.length;
        document.getElementById("failedTransactions").textContent = failedCount;
    }

    function updateActivity(transactions) {
        const successfulTransactions = transactions.filter(
            transaction => transaction.status === "SUCCESS"
        );

        const totalDeposits = successfulTransactions
            .filter(transaction => transaction.type === "DEPOSIT")
            .reduce((sum, transaction) => sum + Number(transaction.amount), 0);

        const totalWithdrawals = successfulTransactions
            .filter(transaction => transaction.type === "WITHDRAW")
            .reduce((sum, transaction) => sum + Number(transaction.amount), 0);

        const totalTransfers = successfulTransactions
            .filter(transaction => transaction.type === "TRANSFER")
            .reduce((sum, transaction) => sum + Number(transaction.amount), 0);

        document.getElementById("totalDeposits").textContent = formatCurrency(totalDeposits);
        document.getElementById("totalWithdrawals").textContent = formatCurrency(totalWithdrawals);
        document.getElementById("totalTransfers").textContent = formatCurrency(totalTransfers);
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
