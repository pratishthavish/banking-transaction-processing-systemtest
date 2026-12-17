
document.addEventListener("DOMContentLoaded", function () {
    setupTransactionForm(
        "depositForm",
        "/api/customer/deposit",
        "Deposit Money",
        "Deposit"
    );

    setupTransactionForm(
        "withdrawForm",
        "/api/customer/withdraw",
        "Withdraw Money",
        "Withdrawal"
    );

    setupTransferForm();
});

function setupTransactionForm(formId, endpoint, buttonText, transactionName) {
    const form = document.getElementById(formId);

    if (!form) {
        return;
    }

    let pendingKey = null;
    let pendingSignature = null;

    form.addEventListener("submit", async function (event) {
        event.preventDefault();

        const accountInput = document.getElementById("account");
        const amountInput = document.getElementById("amount");
        const noteInput = document.getElementById("note");

        const account = accountInput.value.trim();
        const amount = amountInput.value.trim();
        const note = noteInput.value.trim();
        const button = form.querySelector('button[type="submit"]');

        if (!account) {
            showNotification("Customer account could not be verified.", "error");
            return;
        }

        if (!isValidAmount(amount)) {
            showNotification("Enter a valid amount with a maximum of two decimal places.", "error");
            return;
        }

        const signature = JSON.stringify({ account, amount, note });

        if (!pendingKey || pendingSignature !== signature) {
            pendingKey = crypto.randomUUID();
            pendingSignature = signature;
        }

        button.disabled = true;
        button.textContent = "Processing...";

        try {
            const response = await fetch(endpoint, {
                method: "POST",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    amount: amount,
                    note: note,
                    idempotencyKey: pendingKey
                })
            });

            const result = await response.json();

            if (!response.ok || !result.success) {
                showNotification(
                    result.message || transactionName + " failed. Please try again.",
                    "error"
                );
                return;
            }

            showNotification(
                result.message || transactionName + " completed successfully.",
                "success"
            );

            form.reset();
            accountInput.value = account;

            pendingKey = null;
            pendingSignature = null;

        } catch (error) {
            console.error(transactionName + " request failed:", error);

            showNotification(
                "Unable to connect to the server. Retry using the same details.",
                "error"
            );

        } finally {
            button.disabled = false;
            button.textContent = buttonText;
        }
    });
}

function setupTransferForm() {
    const form = document.getElementById("transferForm");

    if (!form) {
        return;
    }

    let pendingKey = null;
    let pendingSignature = null;

    form.addEventListener("submit", async function (event) {
        event.preventDefault();

        const sourceInput = document.getElementById("sourceAccount");
        const destinationInput = document.getElementById("destinationAccount");
        const confirmInput = document.getElementById("confirmAccount");
        const amountInput = document.getElementById("amount");
        const noteInput = document.getElementById("note");

        const sourceAccount = sourceInput.value.trim();
        const destinationAccount = destinationInput.value.trim();
        const confirmAccount = confirmInput.value.trim();
        const amount = amountInput.value.trim();
        const note = noteInput.value.trim();
        const button = form.querySelector('button[type="submit"]');

        if (!sourceAccount) {
            showNotification("Customer account could not be verified.", "error");
            return;
        }

        if (!destinationAccount) {
            showNotification("Please enter the recipient account number.", "error");
            return;
        }

        if (destinationAccount !== confirmAccount) {
            showNotification("Recipient account numbers do not match.", "error");
            return;
        }

        if (destinationAccount === sourceAccount) {
            showNotification("You cannot transfer money to your own account.", "error");
            return;
        }

        if (!isValidAmount(amount)) {
            showNotification("Enter a valid amount with a maximum of two decimal places.", "error");
            return;
        }

        const signature = JSON.stringify({
            sourceAccount,
            destinationAccount,
            amount,
            note
        });

        if (!pendingKey || pendingSignature !== signature) {
            pendingKey = crypto.randomUUID();
            pendingSignature = signature;
        }

        button.disabled = true;
        button.textContent = "Processing...";

        try {
            const response = await fetch("/api/customer/transfer", {
                method: "POST",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    destinationAccount: destinationAccount,
                    amount: amount,
                    note: note,
                    idempotencyKey: pendingKey
                })
            });

            const result = await response.json();

            if (!response.ok || !result.success) {
                showNotification(
                    result.message || "Transfer failed. Please try again.",
                    "error"
                );
                return;
            }

            showNotification(
                result.message || "Transfer completed successfully.",
                "success"
            );

            form.reset();
            sourceInput.value = sourceAccount;

            pendingKey = null;
            pendingSignature = null;

        } catch (error) {
            console.error("Transfer request failed:", error);

            showNotification(
                "Unable to connect to the server. Retry using the same details.",
                "error"
            );

        } finally {
            button.disabled = false;
            button.textContent = "Transfer Money";
        }
    });
}

function isValidAmount(amount) {
    return /^\d+(\.\d{1,2})?$/.test(amount)
        && Number.isFinite(Number(amount))
        && Number(amount) > 0;
}
