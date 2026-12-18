
document.addEventListener("DOMContentLoaded", async () => {
    const topAccountsBody = document.getElementById("topAccountsBody");
    const failedReasons = document.getElementById("failedReasons");
    const failureDetailsSection = document.getElementById("failureDetailsSection");
    const failureDetailsTitle = document.getElementById("failureDetailsTitle");
    const failureDetailsSubtitle = document.getElementById("failureDetailsSubtitle");
    const failureDetailsBody = document.getElementById("failureDetailsBody");
    const closeFailureDetailsBtn = document.getElementById("closeFailureDetailsBtn");
    const dailyTransactionsBody = document.getElementById("dailyTransactionsBody");
    const dailyTransactionType = document.getElementById("dailyTransactionType");
    const dailyTableHead = dailyTransactionsBody.closest("table").querySelector("thead");
    const accountsThresholdBody = document.getElementById("accountsThresholdBody");
    const customerSelect = document.getElementById("customerSelect");
    const customerHistoryBody = document.getElementById("customerHistoryBody");
    const minimumTransactions = document.getElementById("minimumTransactions");
    const viewHistoryBtn = document.getElementById("viewHistory");
    const report5Details = document.getElementById("report5Details");

    const DAILY_PAGE_SIZE = 100;

    let customers = [];
    let topAccountsData = [];
    let failureReportData = [];
    let allFailureDetailsData = [];
    let failureDetailsData = [];
    let selectedFailureReason = null;
    let dailyReportData = [];
    let displayedDailyData = [];
    let dailyLoading = false;
    let thresholdReportData = [];
    let customerHistoryData = [];
    let customerHistoryEmail = null;
    let customerHistoryLoading = false;

    // SHOW/HIDE TABLES FOR REPORTS 1, 3 AND 4
    document.querySelectorAll(".report-toggle-btn[data-target]").forEach(button => {
        const target = document.getElementById(button.dataset.target);
        if (!target) return;

        const updateButton = () => {
            const isVisible = !target.hidden;
            button.textContent = isVisible ? "Hide" : "Show";
            button.setAttribute("aria-expanded", String(isVisible));
        };

        updateButton();

        button.addEventListener("click", () => {
            target.hidden = !target.hidden;
            updateButton();
        });
    });

    // REPORT 2: SHOW/HIDE FAILURE DETAILS
    function setFailureDetailsVisibility(visible) {
        failureDetailsSection.style.display = visible ? "block" : "none";
        closeFailureDetailsBtn.textContent = visible ? "Hide" : "Show";
        closeFailureDetailsBtn.setAttribute("aria-expanded", String(visible));
    }

    closeFailureDetailsBtn.addEventListener("click", () => {
        const isVisible = failureDetailsSection.style.display !== "none";
        setFailureDetailsVisibility(!isVisible);
    });

    // CREATE THE LOAD MORE BUTTON BELOW REPORT 3
    const dailyTableWrapper = dailyTransactionsBody.closest(".table-wrapper");
    const loadMoreDailyBtn = document.createElement("button");
    loadMoreDailyBtn.type = "button";
    loadMoreDailyBtn.id = "loadMoreDailyTransactionsBtn";
    loadMoreDailyBtn.className = "report-button";
    loadMoreDailyBtn.textContent = "Load More Transactions";
    loadMoreDailyBtn.style.display = "none";
    loadMoreDailyBtn.style.marginTop = "15px";
    dailyTableWrapper.insertAdjacentElement("afterend", loadMoreDailyBtn);

    document.getElementById("filterAccounts").addEventListener("click", () => {
        const minimum = Number(minimumTransactions.value);

        if (!Number.isInteger(minimum) || minimum < 1) {
            alert("Please enter a valid minimum transaction count.");
            return;
        }

        loadThresholdReport(minimum);
    });

    // REPORT 5: VIEW/HIDE CUSTOMER HISTORY
    viewHistoryBtn.addEventListener("click", async () => {
        if (customerHistoryLoading) return;

        if (!report5Details.hidden) {
            report5Details.hidden = true;
            viewHistoryBtn.textContent = "View History";
            viewHistoryBtn.setAttribute("aria-expanded", "false");
            return;
        }

        if (!customerSelect.value) {
            alert("Please select a customer first.");
            return;
        }

        viewHistoryBtn.disabled = true;
        viewHistoryBtn.textContent = "Loading...";

        await loadCustomerHistory();

        viewHistoryBtn.disabled = false;
        report5Details.hidden = false;
        viewHistoryBtn.textContent = "Hide History";
        viewHistoryBtn.setAttribute("aria-expanded", "true");
    });

    dailyTransactionType.addEventListener("change", () => loadDailyReport(true));
    loadMoreDailyBtn.addEventListener("click", () => loadDailyReport(false));

    // TOP ACCOUNTS CSV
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

    // FAILURE REPORT CSV
    document.getElementById("exportFailureReportBtn").addEventListener("click", () => {
        if (failureDetailsData.length) {
            exportCSV("NG_Bank_Failed_Transactions", [
                [
                    "Transaction ID",
                    "Account Number",
                    "Source Account",
                    "Destination Account",
                    "Transaction Type",
                    "Amount (INR)",
                    "Date & Time",
                    "Status",
                    "Failure Reason"
                ],
                ...failureDetailsData.map(item => [
                    item.transactionId,
                    item.accountNumber,
                    item.sourceAccountNo,
                    item.destinationAccountNo,
                    item.transactionType,
                    Number(item.amount || 0).toFixed(2),
                    formatDateTime(item.createdAt),
                    item.status,
                    item.reason
                ])
            ]);
            return;
        }

        exportCSV("NG_Bank_Failed_Transactions_By_Reason", [
            ["Failure Reason", "Transaction Count"],
            ...failureReportData.map(item => [
                item.reason || "Unknown reason",
                item.count
            ])
        ]);
    });

    // REPORT 3 CSV
    document.getElementById("exportDailyTransactionsBtn").addEventListener("click", () => {
        const typeLabels = {
            DEPOSIT: "Deposit",
            WITHDRAW: "Withdrawal",
            TRANSFER: "Transfer"
        };

        exportCSV("NG_Bank_Transaction_Details", [
            [
                "Date & Time",
                "Transaction ID",
                "Source Account",
                "Destination Account",
                "Account Number(s)",
                "Transaction Type",
                "Amount (INR)"
            ],
            ...displayedDailyData.map(item => [
                formatDateTime(item.transactionTimestamp),
                item.transactionId,
                item.sourceAccountNo || "N/A",
                item.destinationAccountNo || "N/A",
                getTransactionAccounts(item),
                typeLabels[item.transactionType] || item.transactionType,
                Number(item.amount || 0).toFixed(2)
            ])
        ]);
    });

    // THRESHOLD ACCOUNTS CSV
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

    // CUSTOMER HISTORY CSV
    document.getElementById("exportCustomerHistoryBtn").addEventListener("click", () => {
        if (!customerHistoryData.length) {
            alert("Please select a customer and view their transaction history first.");
            return;
        }

        const customer = customers.find(item => item.email === customerHistoryEmail);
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

    // REPORT 1: TOP ACCOUNTS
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

    // REPORT 2: FAILURE SUMMARY AND ALL TRANSACTION RECORDS
    async function loadFailureReport() {
        try {
            failedReasons.innerHTML = "<p>Loading failure report...</p>";
            failureDetailsTitle.textContent = "All Failed and Rejected Transactions";
            failureDetailsSubtitle.textContent = "Loading transaction records...";
            failureDetailsBody.innerHTML = '<tr><td colspan="7">Loading transactions...</td></tr>';

            setFailureDetailsVisibility(true);

            const [summary, transactions] = await Promise.all([
                apiGet("/api/reports/failed-transactions"),
                apiGet("/api/admin/reports/failed-transactions/all")
            ]);

            failureReportData = summary;
            allFailureDetailsData = transactions;
            selectedFailureReason = null;

            const totalFailed = failureReportData.reduce(
                (sum, item) => sum + Number(item.count || 0), 0
            );

            failedReasons.innerHTML = `
                <div class="reason-card failure-reason-card all-failure-card"
                     role="button"
                     tabindex="0"
                     aria-label="Show all failed and rejected transactions">
                    <span>Total Failed Transactions</span>
                    <h2>${totalFailed}</h2>
                    <small>Click to view all transactions</small>
                </div>
                ${failureReportData.map((item, index) => `
                    <div class="reason-card failure-reason-card"
                         role="button"
                         tabindex="0"
                         data-reason-index="${index}"
                         aria-label="View transactions for ${escapeHTML(item.reason || "Unknown reason")}">
                        <span>${escapeHTML(item.reason || "Unknown reason")}</span>
                        <h2>${Number(item.count || 0)}</h2>
                        <small>Click to view transactions</small>
                    </div>
                `).join("")}
            `;

            renderFailureDetails(allFailureDetailsData, "All Failed and Rejected Transactions");
        } catch (error) {
            console.error("Failure report error:", error);
            failureReportData = [];
            allFailureDetailsData = [];
            failureDetailsData = [];

            failedReasons.innerHTML = `
                <div class="reason-card">
                    <span>Unable to load failure report.</span>
                </div>
            `;

            failureDetailsSubtitle.textContent = "Unable to retrieve transaction records.";
            failureDetailsBody.innerHTML =
                '<tr><td colspan="7">Unable to load failed transactions. Check the API and server logs.</td></tr>';
        }
    }

    // CLICK A FAILURE CARD TO FILTER THE TABLE
    failedReasons.addEventListener("click", event => {
        const card = event.target.closest(".failure-reason-card");
        if (!card) return;

        if (card.classList.contains("all-failure-card")) {
            selectedFailureReason = null;
            renderFailureDetails(
                allFailureDetailsData,
                "All Failed and Rejected Transactions"
            );
            return;
        }

        const index = Number(card.dataset.reasonIndex);
        const item = failureReportData[index];

        if (item) {
            selectedFailureReason = item.reason || "Unknown reason";

            const filtered = allFailureDetailsData.filter(
                transaction => transaction.reason === selectedFailureReason
            );

            renderFailureDetails(filtered, selectedFailureReason);
        }
    });

    failedReasons.addEventListener("keydown", event => {
        if (event.key !== "Enter" && event.key !== " ") return;

        const card = event.target.closest(".failure-reason-card");
        if (!card) return;

        event.preventDefault();
        card.click();
    });

    // DISPLAY FAILED TRANSACTION RECORDS
    function renderFailureDetails(transactions, title) {
        setFailureDetailsVisibility(true);
        failureDetailsTitle.textContent = title;
        failureDetailsData = transactions;

        if (!transactions.length) {
            failureDetailsSubtitle.textContent = "No matching transaction records found.";
            failureDetailsBody.innerHTML =
                '<tr><td colspan="7">No transactions found.</td></tr>';
            return;
        }

        failureDetailsSubtitle.textContent =
            `${transactions.length} transaction record(s) found.`;

        failureDetailsBody.innerHTML = "";

        transactions.forEach(transaction => {
            const row = document.createElement("tr");
            row.innerHTML = `
                <td>${escapeHTML(transaction.transactionId)}</td>
                <td>${escapeHTML(transaction.accountNumber || "—")}</td>
                <td>${escapeHTML(transaction.transactionType)}</td>
                <td>${formatCurrency(transaction.amount)}</td>
                <td>${formatDateTime(transaction.createdAt)}</td>
                <td>
                    <span class="status ${getStatusClass(transaction.status)}">
                        ${escapeHTML(transaction.status)}
                    </span>
                </td>
                <td>${escapeHTML(transaction.reason)}</td>
            `;
            failureDetailsBody.appendChild(row);
        });
    }

    // REPORT 3: PAGINATED INDIVIDUAL TRANSACTIONS
    async function loadDailyReport(reset = false) {
        if (dailyLoading) return;

        dailyLoading = true;
        loadMoreDailyBtn.disabled = true;
        loadMoreDailyBtn.textContent = "Loading...";

        if (reset) {
            dailyReportData = [];
            displayedDailyData = [];
            loadMoreDailyBtn.style.display = "none";
            dailyTransactionsBody.innerHTML =
                '<tr><td colspan="5">Loading transactions...</td></tr>';
        }

        try {
            const selectedType = dailyTransactionType.value;
            let url = `/api/admin/reports/daily-transactions?type=${encodeURIComponent(selectedType)}`;

            if (!reset && dailyReportData.length) {
                const lastItem = dailyReportData[dailyReportData.length - 1];
                url += `&beforeTimestamp=${encodeURIComponent(lastItem.transactionTimestamp)}`;
                url += `&beforeId=${encodeURIComponent(lastItem.transactionId)}`;
            }

            const rows = await apiGet(url);
            const page = Array.isArray(rows) ? rows : [];

            if (reset) {
                dailyReportData = page;
            } else {
                dailyReportData.push(...page);
            }

            displayedDailyData = dailyReportData;
            renderDailyReport();

            loadMoreDailyBtn.style.display =
                page.length === DAILY_PAGE_SIZE ? "inline-block" : "none";

            if (!dailyReportData.length) {
                dailyTransactionsBody.innerHTML =
                    '<tr><td colspan="5">No successful transactions found.</td></tr>';
            }
        } catch (error) {
            console.error("Daily report error:", error);

            if (reset || !dailyReportData.length) {
                dailyReportData = [];
                displayedDailyData = [];
                dailyTransactionsBody.innerHTML =
                    '<tr><td colspan="5">Unable to load transactions.</td></tr>';
            } else {
                alert("Unable to load more transactions. Please try again.");
            }
        } finally {
            dailyLoading = false;
            loadMoreDailyBtn.disabled = false;
            loadMoreDailyBtn.textContent = "Load More Transactions";
        }
    }

    function getTransactionAccounts(item) {
        if (item.transactionType === "TRANSFER") {
            return `${item.sourceAccountNo || "N/A"} → ${item.destinationAccountNo || "N/A"}`;
        }

        return item.sourceAccountNo || item.destinationAccountNo || "N/A";
    }

    // DISPLAY LOADED TRANSACTION RECORDS
    function renderDailyReport() {
        const typeLabels = {
            DEPOSIT: "Deposit",
            WITHDRAW: "Withdrawal",
            TRANSFER: "Transfer"
        };

        dailyTableHead.innerHTML = `
            <tr>
                <th>Date & Time</th>
                <th>Transaction ID</th>
                <th>Account Number(s)</th>
                <th>Transaction Type</th>
                <th>Amount (INR)</th>
            </tr>
        `;

        displayedDailyData = dailyReportData;
        dailyTransactionsBody.innerHTML = "";

        if (!displayedDailyData.length) {
            dailyTransactionsBody.innerHTML =
                '<tr><td colspan="5">No successful transactions found.</td></tr>';
            return;
        }

        displayedDailyData.forEach(item => {
            const row = document.createElement("tr");
            row.innerHTML = `
                <td>${formatDateTime(item.transactionTimestamp)}</td>
                <td>${escapeHTML(item.transactionId || "N/A")}</td>
                <td>${escapeHTML(getTransactionAccounts(item))}</td>
                <td>${escapeHTML(typeLabels[item.transactionType] || item.transactionType || "N/A")}</td>
                <td>${formatCurrency(item.amount)}</td>
            `;
            dailyTransactionsBody.appendChild(row);
        });
    }

    // REPORT 4: THRESHOLD ACCOUNTS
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

    // REPORT 5: CUSTOMER LIST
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

    // REPORT 5: CUSTOMER HISTORY
    async function loadCustomerHistory() {
        const selectedEmail = customerSelect.value;

        if (!selectedEmail) {
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">Please select a customer first.</td></tr>';
            return;
        }

        customerHistoryLoading = true;
        customerHistoryBody.innerHTML = '<tr><td colspan="6">Loading...</td></tr>';
        customerHistoryData = [];

        try {
            const history = await apiGet(
                `/api/admin/reports/customer-history?email=${encodeURIComponent(selectedEmail)}`
            );

            customerHistoryData = history;
            customerHistoryEmail = selectedEmail;

            if (!history.length) {
                customerHistoryBody.innerHTML =
                    '<tr><td colspan="6">No transactions found for this customer.</td></tr>';
                return;
            }

            customerHistoryBody.innerHTML = "";

            history.forEach(transaction => {
                const row = document.createElement("tr");
                row.innerHTML = `
                    <td>${escapeHTML(transaction.id)}</td>
                    <td>${escapeHTML(transaction.accountNumber)}</td>
                    <td>${escapeHTML(transaction.type)}</td>
                    <td>${formatCurrency(transaction.amount)}</td>
                    <td>${formatDateTime(transaction.timestamp)}</td>
                    <td>
                        <span class="status ${getStatusClass(transaction.status)}">
                            ${escapeHTML(transaction.status)}
                        </span>
                    </td>
                `;
                customerHistoryBody.appendChild(row);
            });
        } catch (error) {
            console.error("Customer history error:", error);
            customerHistoryData = [];
            customerHistoryEmail = null;
            customerHistoryBody.innerHTML =
                '<tr><td colspan="6">Unable to load customer history.</td></tr>';
        } finally {
            customerHistoryLoading = false;
        }
    }

    // CSV EXPORT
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

    // FORMATTING HELPERS
    function formatCurrency(amount) {
        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR"
        }).format(Number(amount) || 0);
    }

    function formatDate(value) {
        const date = new Date(`${value}T00:00:00`);

        return Number.isNaN(date.getTime())
            ? escapeHTML(value)
            : date.toLocaleDateString("en-IN", {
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

    // LOAD REPORTS
    await Promise.all([
        loadTopAccounts(),
        loadFailureReport(),
        loadDailyReport(true),
        loadThresholdReport(),
        loadCustomers()
    ]);
});
