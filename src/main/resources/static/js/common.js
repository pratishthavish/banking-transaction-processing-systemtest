
// ========================================
// NG Bank - Common JavaScript Functions
// ========================================

// Display notification messages
function showNotification(message, type = "success") {
    let notification = document.getElementById("notification");

    if (!notification) {
        notification = document.createElement("div");
        notification.id = "notification";
        document.body.appendChild(notification);
    }

    notification.textContent = message;
    notification.className = `notification ${type}`;

    notification.style.display = "block";

    setTimeout(() => {
        notification.style.display = "none";
    }, 3000);
}

// Format amount in Indian Rupees
function formatCurrency(amount) {
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR"
    }).format(amount);
}

// Format date and time
function formatDateTime(date) {
    return new Date(date).toLocaleString("en-IN", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
    });
}

// Confirm an important action
function confirmAction(message) {
    return window.confirm(message);
}

// Clear form fields
function clearForm(formId) {
    const form = document.getElementById(formId);

    if (form) {
        form.reset();
    }
}

// Handle navigation menu active state
document.addEventListener("DOMContentLoaded", () => {
    const currentPage = window.location.pathname.split("/").pop();

    document.querySelectorAll(".customer-sidebar nav a, .admin-sidebar nav a")
        .forEach(link => {
            const linkPage = link.getAttribute("href");

            if (linkPage === currentPage) {
                link.classList.add("active");
            }
        });
});
