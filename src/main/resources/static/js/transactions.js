
document.addEventListener("DOMContentLoaded", async () => {
    const transactionsTableBody = document.getElementById("transactionsTableBody");
    const transactionSearch = document.getElementById("transactionSearch");
    const transactionType = document.getElementById("transactionType");
    const transactionStatus = document.getElementById("transactionStatus");
    const exportTransactionsBtn = document.getElementById("exportTransactionsBtn");

    let allTransactions = [];

    try {
        const accountsResponse = await fetch("/api/accounts");
        if (!accountsResponse.ok) throw new Error("Unable to retrieve accounts.");

        const accounts = await accountsResponse.json();

        const transactionResponses = await Promise.all(
            accounts.map(account =>
                fetch(`/api/accounts/${encodeURIComponent(account.accountNo)}/transactions`)
            )
        );

        if (transactionResponses.some(response => !response.ok)) {
            throw new Error("Unable to retrieve transaction history.");
        }

        const transactionLists = await Promise.all(
            transactionResponses.map(response => response.json())
        );

        const transactionsMap = new Map();

        transactionLists.flat().forEach(transaction => {
            transactionsMap.set(transaction.id, transaction);
        });

        allTransactions = Array.from(transactionsMap.values());
        allTransactions.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

        updateSummary();
        renderTransactions(allTransactions);

    } catch (error) {
        console.error("Transaction loading error:", error);
        transactionsTableBody.innerHTML =
            '<tr><td colspan="7">Unable to load transactions.</td></tr>';
    }

    transactionSearch.addEventListener("input", filterTransactions);
    transactionType.addEventListener("change", filterTransactions);
    transactionStatus.addEventListener("change", filterTransactions);
    exportTransactionsBtn.addEventListener("click", exportTransactionsCSV);

    function updateSummary() {
        const successful = allTransactions.filter(
            transaction => transaction.status === "SUCCESS"
        ).length;

        const failedOrRejected = allTransactions.filter(
            transaction => transaction.status === "FAILED" ||
                transaction.status === "REJECTED"
        ).length;

        document.getElementById("totalTransactions").textContent = allTransactions.length;
        document.getElementById("successfulTransactions").textContent = successful;
        document.getElementById("failedTransactions").textContent = failedOrRejected;
    }

    function getFilteredTransactions() {
        const searchValue = transactionSearch.value.trim().toLowerCase();
        const selectedType = transactionType.value;
        const selectedStatus = transactionStatus.value;

        return allTransactions.filter(transaction => {
            const matchesSearch =
                (transaction.id || "").toLowerCase().includes(searchValue) ||
                (transaction.accountNumber || "").toLowerCase().includes(searchValue) ||
                (transaction.sourceAccountNumber || "").toLowerCase().includes(searchValue) ||
                (transaction.destinationAccountNumber || "").toLowerCase().includes(searchValue);

            const matchesType = !selectedType || transaction.type === selectedType;

            const matchesStatus =
                !selectedStatus ||
                (selectedStatus === "FAILED_REJECTED"
                    ? transaction.status === "FAILED" || transaction.status === "REJECTED"
                    : transaction.status === selectedStatus);

            return matchesSearch && matchesType && matchesStatus;
        });
    }

    function filterTransactions() {
        renderTransactions(getFilteredTransactions());
    }

    function renderTransactions(transactions) {
        transactionsTableBody.innerHTML = "";

        if (!transactions.length) {
            transactionsTableBody.innerHTML =
                '<tr><td colspan="7">No transactions found.</td></tr>';
            return;
        }

        transactions.forEach(transaction => {
            const row = document.createElement("tr");

            row.innerHTML = `
                <td>${escapeHTML(transaction.id)}</td>
                <td>${escapeHTML(transaction.accountNumber)}</td>
                <td>${escapeHTML(transaction.type)}</td>
                <td>${formatCurrency(transaction.amount)}</td>
                <td>${formatDate(transaction.timestamp)}</td>
                <td><span class="status ${getStatusClass(transaction.status)}">${escapeHTML(transaction.status)}</span></td>
                <td><button class="table-action" data-transaction="${escapeHTML(transaction.id)}" data-account="${escapeHTML(transaction.accountNumber)}">View</button></td>
            `;

            transactionsTableBody.appendChild(row);
        });
    }

    function exportTransactionsCSV() {
        const transactions = getFilteredTransactions();

        if (!transactions.length) {
            alert("No transactions available to export.");
            return;
        }

        const headers = [
            "Transaction ID",
            "Account Number",
            "Source Account",
            "Destination Account",
            "Type",
            "Amount (INR)",
            "Date & Time",
            "Note",
            "Status"
        ];

        const rows = transactions.map(transaction => [
            transaction.id,
            transaction.accountNumber,
            transaction.sourceAccountNumber,
            transaction.destinationAccountNumber,
            transaction.type,
            transaction.amount,
            transaction.timestamp,
            transaction.note,
            transaction.status
        ]);

        const csvContent = [headers, ...rows]
            .map(row => row.map(csvEscape).join(","))
            .join("\r\n");

        const blob = new Blob(["\uFEFF" + csvContent], {
            type: "text/csv;charset=utf-8;"
        });

        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");

        link.href = url;
        link.download = `NG_Bank_Transactions_${new Date().toISOString().slice(0, 10)}.csv`;

        document.body.appendChild(link);
        link.click();
        link.remove();

        URL.revokeObjectURL(url);
    }

    function csvEscape(value) {
        let text = String(value ?? "");

        if (/^[=+\-@\t\r]/.test(text)) {
            text = "'" + text;
        }

        return `"${text.replace(/"/g, '""')}"`;
    }

    transactionsTableBody.addEventListener("click", event => {
        const button = event.target.closest(".table-action");
        if (!button) return;

        const transactionId = button.dataset.transaction;
        const accountNumber = button.dataset.account;

        if (!transactionId || !accountNumber) return;

        window.location.href =
            `transaction-details.html?id=${encodeURIComponent(transactionId)}&accountNo=${encodeURIComponent(accountNumber)}`;
    });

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
