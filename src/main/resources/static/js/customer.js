
document.addEventListener("DOMContentLoaded", async function () {
    document.body.style.visibility = "hidden";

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

        if (!result.success || !result.authenticated) {
            window.location.replace("login.html");
            return;
        }

        // Populate the logged-in customer's account number.
        const accountInput = document.getElementById("account");
        const sourceAccountInput = document.getElementById("sourceAccount");

        if (accountInput && result.accountNumber) {
            accountInput.value = result.accountNumber;
        }

        if (sourceAccountInput && result.accountNumber) {
            sourceAccountInput.value = result.accountNumber;
        }

        document.body.style.visibility = "visible";

    } catch (error) {
        console.error("Customer session verification failed:", error);
        window.location.replace("login.html");
    }
});

document.addEventListener("click", async function (event) {
    const logoutLink = event.target.closest(".logout-link");

    if (!logoutLink) {
        return;
    }

    event.preventDefault();

    try {
        const response = await fetch("/api/customer/logout", {
            method: "POST",
            credentials: "same-origin"
        });

        if (!response.ok) {
            alert("Unable to log out. Please try again.");
            return;
        }

        window.location.replace("login.html");

    } catch (error) {
        console.error("Customer logout failed:", error);
        alert("Unable to connect to the server. Please try again.");
    }
});
