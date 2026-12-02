
document.addEventListener("DOMContentLoaded", async () => {
    const topAccountsBody = document.getElementById("topAccountsBody");
    const failedReasons = document.getElementById("failedReasons");
    const dailyTransactionsBody = document.getElementById("dailyTransactionsBody");
    const accountsThresholdBody = document.getElementById("accountsThresholdBody");
    const customerSelect = document.getElementById("customerSelect");
    const customerHistoryBody = document.getElementById("customerHistoryBody");
    const minimumTransactions = document.getElementById("minimumTransactions");

    let accountData = [];
    let allTransactions = [];
    let customers = [];
    let topAccountsData = [];
    let failureReportData = [];
    let dailyReportData = [];
    let thresholdReportData = [];
    let customerHistoryData = [];

    try {
        const accountsResponse = await fetch("/api/accounts");
        if (!accountsResponse.ok) throw new Error("Unable to retrieve accounts.");

        const accounts = await accountsResponse.json();

        const responses = await Promise.all(
            accounts.map(account =>
                fetch(`/api/accounts/${encodeURIComponent(account.accountNo)}/transactions`)
            )
        );

        if (responses.some(response => !response.ok)) {
            throw new Error("Unable to retrieve transaction histories.");
        }

        const transactionLists = await Promise.all(
            responses.map(response => response.json())
        );

        accountData = accounts.map((account, index) => ({
            account,
            transactions: transactionLists[index]
        }));

        const transactionMap = new Map();

        transactionLists.flat().forEach(transaction => {
            transactionMap.set(transaction.id, transaction);
        });

        allTransactions = Array.from(transactionMap.values());
        allTransactions.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

        loadTopAccounts();
        await loadFailureReport();
        loadDailyReport();
        loadThresholdReport();
        loadCustomers();

    } catch (error) {
        console.error("Reports loading error:", error);
        topAccountsBody.innerHTML = '<tr><td colspan="5">Unable to load report.</td></tr>';
        failedReasons.innerHTML = '<div class="reason-card"><span>Unable to load report</span></div>';
        dailyTransactionsBody.innerHTML = '<tr><td colspan="5">Unable to load report.</td></tr>';
        accountsThresholdBody.innerHTML = '<tr><td colspan="3">Unable to load report.</td></tr>';
        customerSelect.innerHTML = '<option value="">Unable to load customers</option>';
    }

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
                item.account.accountNo,
                item.account.customerName,
                item.count,
                item.amount.toFixed(2)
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
                item.account.accountNo,
                item.account.customerName,
                item.transactions.length
            ])
        ]);
    });

    document.getElementById("exportCustomerHistoryBtn").addEventListener("click", () => {
        if (!customerHistoryData.length) {
            alert("Please select a customer and view their transaction history first.");
            return;
        }

        const customer = customers.find(item => item.email === customerSelect.value);
        const customerName = customer ? customer.name.replace(/[^a-z0-9_-]/gi, "_") : "Customer";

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

    function loadTopAccounts() {
        const rankedAccounts = accountData.map(({account, transactions}) => {
            const successfulAmount = transactions
                .filter(transaction => transaction.status === "SUCCESS")
                .reduce((sum, transaction) => sum + Number(transaction.amount), 0);

            return {
                account,
                count: transactions.length,
                amount: successfulAmount
            };
        });

        rankedAccounts.sort((a, b) => b.count - a.count);
        topAccountsData = rankedAccounts.slice(0, 10);
        topAccountsBody.innerHTML = "";

        if (!rankedAccounts.length) {
            topAccountsBody.innerHTML = '<tr><td colspan="5">No accounts found.</td></tr>';
            return;
        }

        topAccountsData.forEach((item, index) => {
            const row = document.createElement("tr");

            row.innerHTML = `
                <td>${index + 1}</td>
                <td>${escapeHTML(item.account.accountNo)}</td>
                <td>${escapeHTML(item.account.customerName)}</td>
                <td>${item.count}</td>
                <td>${formatCurrency(item.amount)}</td>
            `;

            topAccountsBody.appendChild(row);
        });
    }

    async function loadFailureReport() {
        failedReasons.innerHTML = "<p>Loading failure report...</p>";
        failureReportData = [];

        try {
            const response = await fetch("/api/reports/failed-transactions");

            if (!response.ok) {
                throw new Error("Unable to retrieve failure report.");
            }

            failureReportData = await response.json();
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
                (sum, item) => sum + Number(item.count), 0
            );

            failedReasons.innerHTML = `
                <div class="reason-card">
                    <span>Total Failed Transactions</span>
                    <h2>${totalFailed}</h2>
                </div>
                ${failureReportData.map(item => `
                    <div class="reason-card">
                        <span>${escapeHTML(item.reason || "Unknown reason")}</span>
                        <h2>${Number(item.count)}</h2>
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

    function loadDailyReport() {
        const dailyData = new Map();

        allTransactions
            .filter(transaction => transaction.status === "SUCCESS")
            .forEach(transaction => {
                const date = new Date(transaction.timestamp);

                if (Number.isNaN(date.getTime())) return;

                const dateKey = [
                    date.getFullYear(),
                    String(date.getMonth() + 1).padStart(2, "0"),
                    String(date.getDate()).padStart(2, "0")
                ].join("-");

                if (!dailyData.has(dateKey)) {
                    dailyData.set(dateKey, {
                        deposits: 0,
                        withdrawals: 0,
                        transfers: 0
                    });
                }

                const day = dailyData.get(dateKey);
                const amount = Number(transaction.amount) || 0;

                if (transaction.type === "DEPOSIT") day.deposits += amount;
                if (transaction.type === "WITHDRAW") day.withdrawals += amount;
                if (transaction.type === "TRANSFER") day.transfers += amount;
            });

        const sortedDays = Array.from(dailyData.entries())
            .sort((a, b) => b[0].localeCompare(a[0]));

        dailyTransactionsBody.innerHTML = "";

        dailyReportData = sortedDays.map(([date, data]) => ({
            date,
            ...data,
            total: data.deposits + data.withdrawals + data.transfers
        }));

        if (!sortedDays.length) {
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
    }

    function loadThresholdReport(minimum = Number(minimumTransactions.value)) {
        const filteredAccounts = accountData
            .filter(item => item.transactions.length > minimum)
            .sort((a, b) => b.transactions.length - a.transactions.length);

        thresholdReportData = filteredAccounts;
        accountsThresholdBody.innerHTML = "";

        if (!filteredAccounts.length) {
            accountsThresholdBody.innerHTML =
                '<tr><td colspan="3">No accounts match this transaction count.</td></tr>';
            return;
        }

        filteredAccounts.forEach(item => {
            const row = document.createElement("tr");

            row.innerHTML = `
                <td>${escapeHTML(item.account.accountNo)}</td>
                <td>${escapeHTML(item.account.customerName)}</td>
                <td>${item.transactions.length}</td>
            `;

            accountsThresholdBody.appendChild(row);
        });
    }

    function loadCustomers() {
        const customerMap = new Map();

        accountData.forEach(item => {
            const email = (item.account.email || "").trim().toLowerCase();
            if (!email) return;

            if (!customerMap.has(email)) {
                customerMap.set(email, {
                    email,
                    name: item.account.customerName,
                    accounts: []
                });
            }

            customerMap.get(email).accounts.push(item);
        });

        customers = Array.from(customerMap.values())
            .sort((a, b) => a.name.localeCompare(b.name));

        customerSelect.innerHTML = '<option value="">Choose a customer</option>';

        customers.forEach(customer => {
            const option = document.createElement("option");
            option.value = customer.email;
            option.textContent = `${customer.name} - ${customer.email}`;
            customerSelect.appendChild(option);
        });
    }

    function loadCustomerHistory() {
        const selectedEmail = customerSelect.value;

        customerHistoryBody.innerHTML = "";
        customerHistoryData = [];

        if (!selectedEmail) {
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">Please select a customer first.</td></tr>';
            return;
        }

        const customer = customers.find(item => item.email === selectedEmail);

        if (!customer) return;

        const transactionMap = new Map();

        customer.accounts.forEach(item => {
            item.transactions.forEach(transaction => {
                transactionMap.set(transaction.id, {
                    ...transaction,
                    accountNumber: transaction.accountNumber || item.account.accountNo
                });
            });
        });

        const transactions = Array.from(transactionMap.values())
            .sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));

        customerHistoryData = transactions;

        if (!transactions.length) {
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">No transactions found for this customer.</td></tr>';
            return;
        }

        transactions.forEach(transaction => {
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
        return date.toLocaleDateString("en-IN", {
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
});
