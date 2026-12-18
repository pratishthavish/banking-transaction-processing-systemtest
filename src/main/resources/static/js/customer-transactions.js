
document.addEventListener("DOMContentLoaded", function () {
    const loading = document.getElementById("statementLoading");
    const error = document.getElementById("statementError");
    const empty = document.getElementById("statementEmpty");
    const tableWrapper = document.getElementById("statementTableWrapper");
    const tableBody = document.getElementById("statementTableBody");
    const accountLabel = document.getElementById("statementAccount");
    const refreshButton = document.getElementById("refreshStatement");

    let customerAccount = null;

    refreshButton.addEventListener("click", loadStatement);

    initializeStatement();

    async function initializeStatement() {
        try {
            const response = await fetch("/api/customer/session", {
                method: "GET",
                credentials: "same-origin",
                cache: "no-store"
            });

            if (!response.ok) {
                window.location.replace("login.html");
                return;
            }

            const result = await response.json();

            if (!result.success || !result.authenticated || !result.accountNumber) {
                window.location.replace("login.html");
                return;
            }

            customerAccount = result.accountNumber;
            accountLabel.textContent = "Account Number: " + customerAccount;

            await loadStatement();

        } catch (exception) {
            console.error("Unable to verify customer session:", exception);
            showError("Unable to connect to the banking service.");
        }
    }

    async function loadStatement() {
        if (!customerAccount) {
            return;
        }

        loading.style.display = "block";
        error.style.display = "none";
        empty.style.display = "none";
        tableWrapper.style.display = "none";
        tableBody.replaceChildren();
        refreshButton.disabled = true;

        try {
            const response = await fetch(
                "/api/accounts/" + encodeURIComponent(customerAccount) + "/transactions",
                {
                    method: "GET",
                    credentials: "same-origin",
                    cache: "no-store"
                }
            );

            if (response.status === 401) {
                window.location.replace("login.html");
                return;
            }

            if (response.status === 403) {
                showError("You are not authorized to view these transactions.");
                return;
            }

            if (!response.ok) {
                throw new Error("Unable to retrieve transaction history.");
            }

            const transactions = await response.json();

            if (!Array.isArray(transactions)) {
                throw new Error("Invalid transaction history response.");
            }

            loading.style.display = "none";

            if (transactions.length === 0) {
                empty.style.display = "block";
                return;
            }

            transactions.forEach(addTransactionRow);
            tableWrapper.style.display = "block";

        } catch (exception) {
            console.error("Transaction history request failed:", exception);
            showError("Unable to load your account statement. Please try again.");
        } finally {
            loading.style.display = "none";
            refreshButton.disabled = false;
        }
    }

    function addTransactionRow(transaction) {
        const row = document.createElement("tr");

        const type = String(transaction.type || "UNKNOWN").toUpperCase();
        const status = String(transaction.status || "UNKNOWN").toUpperCase();

        const idCell = document.createElement("td");
        idCell.textContent = transaction.id || "-";

        const dateCell = document.createElement("td");
        dateCell.textContent = formatTimestamp(transaction.timestamp);

        const typeCell = document.createElement("td");
        const direction = getTransactionDirection(transaction, type);

        typeCell.textContent = direction.label;

        const descriptionCell = document.createElement("td");
        descriptionCell.textContent = transaction.note || "-";

        const amountCell = document.createElement("td");
        amountCell.textContent = formatAmount(transaction.amount);
        amountCell.classList.add(direction.className);

        const statusCell = document.createElement("td");
        const statusLabel = document.createElement("span");
        statusLabel.textContent = status;
        statusLabel.classList.add(getStatusClass(status));
        statusCell.appendChild(statusLabel);

        row.append(
            idCell,
            dateCell,
            typeCell,
            descriptionCell,
            amountCell,
            statusCell
        );

        tableBody.appendChild(row);
    }

    function getTransactionDirection(transaction, type) {
        if (type === "DEPOSIT") {
            return { label: "Deposit", className: "credit" };
        }

        if (type === "WITHDRAWAL" || type === "WITHDRAW") {
            return { label: "Withdrawal", className: "debit" };
        }

        if (type.includes("TRANSFER")) {
            if (transaction.sourceAccountNumber === customerAccount) {
                return { label: "Transfer Sent", className: "debit" };
            }

            if (transaction.destinationAccountNumber === customerAccount) {
                return { label: "Transfer Received", className: "credit" };
            }

            return { label: "Transfer", className: "" };
        }

        return { label: type, className: "" };
    }

    function formatAmount(amount) {
        const value = Number(amount);

        if (!Number.isFinite(value)) {
            return "-";
        }

        return new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: "INR",
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        }).format(value);
    }

    function formatTimestamp(timestamp) {
        if (!timestamp) {
            return "-";
        }

        let date;

        if (Array.isArray(timestamp)) {
            const [year, month, day, hour = 0, minute = 0, second = 0, nano = 0] = timestamp;

            date = new Date(
                year,
                month - 1,
                day,
                hour,
                minute,
                second,
                Math.floor(nano / 1000000)
            );
        } else {
            date = new Date(timestamp);
        }

        if (Number.isNaN(date.getTime())) {
            return String(timestamp);
        }

        return date.toLocaleString("en-IN");
    }

    function getStatusClass(status) {
        if (status === "SUCCESS") {
            return "status-success";
        }

        if (status === "FAILED" || status === "REJECTED") {
            return "status-failed";
        }

        return "";
    }

    function showError(message) {
        loading.style.display = "none";
        empty.style.display = "none";
        tableWrapper.style.display = "none";
        error.textContent = message;
        error.style.display = "block";
    }
});
