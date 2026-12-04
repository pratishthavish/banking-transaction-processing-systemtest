
document.addEventListener("DOMContentLoaded", async function () {
    const loginUrl = "login.html";

    // Verify customer session before displaying the dashboard.
    document.body.style.visibility = "hidden";

    try {
        const response = await fetch("/api/customer/session", {
            method: "GET",
            credentials: "same-origin",
            cache: "no-store"
        });

        if (!response.ok) {
            window.location.replace(loginUrl);
            return;
        }

        const result = await response.json();

        if (!result.success || !result.authenticated) {
            window.location.replace(loginUrl);
            return;
        }

        // Display authenticated customer's account number.
        const welcomeHeading = document.querySelector(".customer-header h1");

        if (welcomeHeading) {
            welcomeHeading.textContent =
                "Welcome back! Account: " + result.accountNumber;
        }

        document.body.style.visibility = "visible";

    } catch (error) {
        console.error("Customer session verification failed:", error);
        window.location.replace(loginUrl);
    }
});

// Customer logout.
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
