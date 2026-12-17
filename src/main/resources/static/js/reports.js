
document.addEventListener("DOMContentLoaded", async () => {
    const topAccountsBody = document.getElementById("topAccountsBody");
    const failedReasons = document.getElementById("failedReasons");
    const dailyTransactionsBody = document.getElementById("dailyTransactionsBody");
    const accountsThresholdBody = document.getElementById("accountsThresholdBody");
    const customerSelect = document.getElementById("customerSelect");
    const customerHistoryBody = document.getElementById("customerHistoryBody");
    const minimumTransactions = document.getElementById("minimumTransactions");

    let customers = [];
    let topAccountsData = [];
    let failureReportData = [];
    let dailyReportData = [];
    let thresholdReportData = [];
    let customerHistoryData = [];

    document.getElementById("filterAccounts").addEventListener("click", () => {
        const minimum = Number(minimumTransactions.value);
        if (!Number.isInteger(minimum) || minimum < 1) {
            alert("Please enter a valid minimum transaction count.");
            return;
        }
        loadThresholdReport(minimum);
    });

    document.getElementById("viewHistory").addEventListener("click", loadCustomerHistory);

    document.getElementById("exportTopAccountsBtn").addEventListener("click", () => {
        exportCSV("NG_Bank_Top_Accounts", [
            ["Rank", "Account Number", "Customer", "Transaction Count", "Successful Transaction Amount (INR)"],
            ...topAccountsData.map((item, index) => [
                index + 1,
                item.accountNo,
                item.customerName,
                item.transactionCount,
                Number(item.successfulAmount || 0).toFixed(2)
            ])
        ]);
    });

    document.getElementById("exportFailureReportBtn").addEventListener("click", () => {
        exportCSV("NG_Bank_Failed_Transactions_By_Reason", [
            ["Failure Reason", "Transaction Count"],
            ...failureReportData.map(item => [
                item.reason || "Unknown reason",
                item.count
            ])
        ]);
    });

    document.getElementById("exportDailyTransactionsBtn").addEventListener("click", () => {
        exportCSV("NG_Bank_Daily_Transactions", [
            ["Date", "Deposits (INR)", "Withdrawals (INR)", "Transfers (INR)", "Total Amount (INR)"],
            ...dailyReportData.map(item => [
                item.date,
                item.deposits.toFixed(2),
                item.withdrawals.toFixed(2),
                item.transfers.toFixed(2),
                item.total.toFixed(2)
            ])
        ]);
    });

    document.getElementById("exportThresholdAccountsBtn").addEventListener("click", () => {
        exportCSV("NG_Bank_Accounts_Transaction_Threshold", [
            ["Account Number", "Customer", "Transaction Count"],
            ...thresholdReportData.map(item => [
                item.accountNo,
                item.customerName,
                item.transactionCount
            ])
        ]);
    });

    document.getElementById("exportCustomerHistoryBtn").addEventListener("click", () => {
        if (!customerHistoryData.length) {
            alert("Please select a customer and view their transaction history first.");
            return;
        }

        const customer = customers.find(item => item.email === customerSelect.value);
        const customerName = customer
            ? customer.name.replace(/[^a-z0-9_-]/gi, "_")
            : "Customer";

        exportCSV(`NG_Bank_${customerName}_Transaction_History`, [
            ["Transaction ID", "Account Number", "Type", "Amount (INR)", "Date & Time", "Status"],
            ...customerHistoryData.map(transaction => [
                transaction.id,
                transaction.accountNumber,
                transaction.type,
                Number(transaction.amount).toFixed(2),
                formatDateTime(transaction.timestamp),
                transaction.status
            ])
        ]);
    });

    async function apiGet(url) {
        const response = await fetch(url, {
            method: "GET",
            credentials: "same-origin",
            headers: { "Accept": "application/json" }
        });

        if (response.status === 401) {
            window.location.replace("/admin/login.html");
            throw new Error("Admin session expired.");
        }

        if (!response.ok) {
            throw new Error(`Request failed (${response.status})`);
        }

        return response.json();
    }

    async function loadTopAccounts() {
        try {
            topAccountsBody.innerHTML = '<tr><td colspan="5">Loading...</td></tr>';
            topAccountsData = await apiGet("/api/admin/reports/top-accounts");

            if (!topAccountsData.length) {
                topAccountsBody.innerHTML = '<tr><td colspan="5">No account transactions found.</td></tr>';
                return;
            }

            topAccountsBody.innerHTML = "";
            topAccountsData.forEach((item, index) => {
                const row = document.createElement("tr");
                row.innerHTML = `
                    <td>${index + 1}</td>
                    <td>${escapeHTML(item.accountNo)}</td>
                    <td>${escapeHTML(item.customerName)}</td>
                    <td>${Number(item.transactionCount)}</td>
                    <td>${formatCurrency(item.successfulAmount)}</td>
                `;
                topAccountsBody.appendChild(row);
            });
        } catch (error) {
            console.error("Top accounts report error:", error);
            topAccountsBody.innerHTML = '<tr><td colspan="5">Unable to load top accounts.</td></tr>';
        }
    }

    async function loadFailureReport() {
        try {
            failedReasons.innerHTML = "<p>Loading failure report...</p>";
            failureReportData = await apiGet("/api/reports/failed-transactions");
            failedReasons.innerHTML = "";

            if (!failureReportData.length) {
                failedReasons.innerHTML = `
                    <div class="reason-card">
                        <span>No failed transactions found.</span>
                        <h2>0</h2>
                    </div>
                `;
                return;
            }

            const totalFailed = failureReportData.reduce(
                (sum, item) => sum + Number(item.count || 0), 0
            );

            failedReasons.innerHTML = `
                <div class="reason-card">
                    <span>Total Failed Transactions</span>
                    <h2>${totalFailed}</h2>
                </div>
                ${failureReportData.map(item => `
                    <div class="reason-card">
                        <span>${escapeHTML(item.reason || "Unknown reason")}</span>
                        <h2>${Number(item.count || 0)}</h2>
                        <small>Transactions</small>
                    </div>
                `).join("")}
            `;
        } catch (error) {
            console.error("Failure report error:", error);
            failureReportData = [];
            failedReasons.innerHTML = `
                <div class="reason-card">
                    <span>Unable to load failure report.</span>
                </div>
            `;
        }
    }

    async function loadDailyReport() {
        try {
            dailyTransactionsBody.innerHTML = '<tr><td colspan="5">Loading...</td></tr>';
            const rows = await apiGet("/api/admin/reports/daily-transactions");
            const dailyData = new Map();

            rows.forEach(item => {
                const date = String(item.transactionDate).slice(0, 10);
                if (!date || date === "undefined") return;

                if (!dailyData.has(date)) {
                    dailyData.set(date, {
                        deposits: 0,
                        withdrawals: 0,
                        transfers: 0
                    });
                }

                const day = dailyData.get(date);
                const amount = Number(item.totalAmount) || 0;

                if (item.transactionType === "DEPOSIT") day.deposits += amount;
                if (item.transactionType === "WITHDRAW") day.withdrawals += amount;
                if (item.transactionType === "TRANSFER") day.transfers += amount;
            });

            dailyReportData = Array.from(dailyData.entries())
                .map(([date, data]) => ({
                    date,
                    ...data,
                    total: data.deposits + data.withdrawals + data.transfers
                }))
                .sort((a, b) => b.date.localeCompare(a.date));

            dailyTransactionsBody.innerHTML = "";

            if (!dailyReportData.length) {
                dailyTransactionsBody.innerHTML =
                    '<tr><td colspan="5">No successful transactions found.</td></tr>';
                return;
            }

            dailyReportData.forEach(item => {
                const row = document.createElement("tr");
                row.innerHTML = `
                    <td>${formatDate(item.date)}</td>
                    <td>${formatCurrency(item.deposits)}</td>
                    <td>${formatCurrency(item.withdrawals)}</td>
                    <td>${formatCurrency(item.transfers)}</td>
                    <td>${formatCurrency(item.total)}</td>
                `;
                dailyTransactionsBody.appendChild(row);
            });
        } catch (error) {
            console.error("Daily report error:", error);
            dailyReportData = [];
            dailyTransactionsBody.innerHTML =
                '<tr><td colspan="5">Unable to load daily transactions.</td></tr>';
        }
    }

    async function loadThresholdReport(minimum = Number(minimumTransactions.value)) {
        try {
            accountsThresholdBody.innerHTML = '<tr><td colspan="3">Loading...</td></tr>';
            thresholdReportData = await apiGet(
                `/api/admin/reports/threshold-accounts?minimum=${encodeURIComponent(minimum)}`
            );

            accountsThresholdBody.innerHTML = "";

            if (!thresholdReportData.length) {
                accountsThresholdBody.innerHTML =
                    '<tr><td colspan="3">No accounts match this transaction count.</td></tr>';
                return;
            }

            thresholdReportData.forEach(item => {
                const row = document.createElement("tr");
                row.innerHTML = `
                    <td>${escapeHTML(item.accountNo)}</td>
                    <td>${escapeHTML(item.customerName)}</td>
                    <td>${Number(item.transactionCount)}</td>
                `;
                accountsThresholdBody.appendChild(row);
            });
        } catch (error) {
            console.error("Threshold report error:", error);
            thresholdReportData = [];
            accountsThresholdBody.innerHTML =
                '<tr><td colspan="3">Unable to load threshold report.</td></tr>';
        }
    }

    async function loadCustomers() {
        try {
            customerSelect.innerHTML = '<option value="">Loading customers...</option>';
            customers = await apiGet("/api/admin/reports/customers");
            customerSelect.innerHTML = '<option value="">Choose a customer</option>';

            customers.forEach(customer => {
                const option = document.createElement("option");
                option.value = customer.email;
                option.textContent = `${customer.name} - ${customer.email}`;
                customerSelect.appendChild(option);
            });

            if (!customers.length) {
                customerSelect.innerHTML = '<option value="">No customers found</option>';
            }
        } catch (error) {
            console.error("Customer list error:", error);
            customerSelect.innerHTML = '<option value="">Unable to load customers</option>';
        }
    }

    async function loadCustomerHistory() {
        const selectedEmail = customerSelect.value;
        customerHistoryBody.innerHTML = "";
        customerHistoryData = [];

        if (!selectedEmail) {
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">Please select a customer first.</td></tr>';
            return;
        }

        try {
            customerHistoryBody.innerHTML = '<tr><td colspan="6">Loading...</td></tr>';
            customerHistoryData = await apiGet(
                `/api/admin/reports/customer-history?email=${encodeURIComponent(selectedEmail)}`
            );

            if (!customerHistoryData.length) {
                customerHistoryBody.innerHTML =
                    '<tr><td colspan="6">No transactions found for this customer.</td></tr>';
                return;
            }

            customerHistoryBody.innerHTML = "";
            customerHistoryData.forEach(transaction => {
                const row = document.createElement("tr");
                row.innerHTML = `
                    <td>${escapeHTML(transaction.id)}</td>
                    <td>${escapeHTML(transaction.accountNumber)}</td>
                    <td>${escapeHTML(transaction.type)}</td>
                    <td>${formatCurrency(transaction.amount)}</td>
                    <td>${formatDateTime(transaction.timestamp)}</td>
                    <td><span class="status ${getStatusClass(transaction.status)}">${escapeHTML(transaction.status)}</span></td>
                `;
                customerHistoryBody.appendChild(row);
            });
        } catch (error) {
            console.error("Customer history error:", error);
            customerHistoryData = [];
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">Unable to load customer history.</td></tr>';
        }
    }

    function exportCSV(fileName, rows) {
        if (!rows || rows.length <= 1) {
            alert("No report data available to export.");
            return;
        }

        const csvContent = "\uFEFF" + rows.map(row =>
            row.map(value => {
                let text = String(value ?? "");
                if (/^[\s]*[=+\-@]/.test(text)) {
                    text = "'" + text;
                }
                return `"${text.replace(/"/g, '""')}"`;
            }).join(",")
        ).join("\r\n");

        const blob = new Blob([csvContent], {
            type: "text/csv;charset=utf-8;"
        });

        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = `${fileName}_${new Date().toISOString().slice(0, 10)}.csv`;
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }

    function formatCurrency(amount) {
        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR"
        }).format(Number(amount) || 0);
    }

    function formatDate(value) {
        const date = new Date(`${value}T00:00:00`);
        return Number.isNaN(date.getTime()) ? escapeHTML(value) : date.toLocaleDateString("en-IN", {
            day: "2-digit",
            month: "short",
            year: "numeric"
        });
    }

    function formatDateTime(value) {
        if (!value) return "—";
        const date = new Date(value);
        return Number.isNaN(date.getTime()) ? escapeHTML(value) : date.toLocaleString("en-IN");
    }

    function getStatusClass(status) {
        if (status === "SUCCESS") return "success";
        if (status === "FAILED" || status === "REJECTED") return "failed";
        return "";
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

    // Load independent reports in parallel.
    await Promise.all([
        loadTopAccounts(),
        loadFailureReport(),
        loadDailyReport(),
        loadThresholdReport(),
        loadCustomers()
    ]);
});
