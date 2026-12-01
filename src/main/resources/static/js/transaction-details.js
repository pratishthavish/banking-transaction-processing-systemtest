
document.addEventListener("DOMContentLoaded", async () => {
    const transactionDetails = document.getElementById("transactionDetails");

    const params = new URLSearchParams(window.location.search);
    const transactionId = params.get("id");
    const accountNumber = params.get("accountNo");

    if (!transactionId || !accountNumber) {
        transactionDetails.innerHTML = "<p>Transaction information is missing.</p>";
        return;
    }

    try {
        const response = await fetch(`/api/accounts/${encodeURIComponent(accountNumber)}/transactions`);

        if (!response.ok) {
            throw new Error("Unable to retrieve transaction information.");
        }

        const transactions = await response.json();
        const transaction = transactions.find(item => item.id === transactionId);

        if (!transaction) {
            transactionDetails.innerHTML = "<p>Transaction not found.</p>";
            return;
        }

        transactionDetails.innerHTML = `
            <div class="customer-summary">
                <div class="stat-card">
                    <p>Transaction Type</p>
                    <h2>${escapeHTML(transaction.type)}</h2>
                </div>
                <div class="stat-card">
                    <p>Transaction Amount</p>
                    <h2>${formatCurrency(transaction.amount)}</h2>
                </div>
                <div class="stat-card">
                    <p>Transaction Status</p>
                    <h2>${escapeHTML(transaction.status)}</h2>
                </div>
            </div>
            <div class="account-info">
                <p><strong>Transaction ID:</strong> ${escapeHTML(transaction.id)}</p>
                <p><strong>Account Number:</strong> ${escapeHTML(transaction.accountNumber)}</p>
                <p><strong>Source Account:</strong> ${escapeHTML(transaction.sourceAccountNumber || "—")}</p>
                <p><strong>Destination Account:</strong> ${escapeHTML(transaction.destinationAccountNumber || "—")}</p>
                <p><strong>Note:</strong> ${escapeHTML(transaction.note || "—")}</p>
                <p><strong>Date & Time:</strong> ${formatDate(transaction.timestamp)}</p>
            </div>
        `;
    } catch (error) {
        console.error("Transaction details error:", error);
        transactionDetails.innerHTML = "<p>Unable to load transaction details.</p>";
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
