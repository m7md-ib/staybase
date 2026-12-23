// Prevents double submission. Buttons are restored when the browser returns to a cached page.
document.addEventListener("submit", (event) => {
  // After the form data is collected: a disabled button would not send its own value.
  setTimeout(() => event.target.querySelectorAll("button").forEach((button) => (button.disabled = true)));
});
document.addEventListener("click", (event) => {
  if (event.target.closest("[data-print]")) {
    window.print();
  }
});
window.addEventListener("pageshow", () => {
  document.querySelectorAll("button:disabled").forEach((button) => (button.disabled = false));
});
document.querySelector(".error-summary")?.focus();

// New orders for reception, news about orders for guests. The server does not count this as activity.
const badge = document.querySelector("[data-alerts]");
if (badge) {
  const changed = document.querySelector("[data-changed]");
  const ask = async () => {
    try {
      const response = await fetch(badge.dataset.alerts);
      if (response.redirected || response.status === 401) {
        clearInterval(timer); // Logged out.
        return;
      }
      const { count } = await response.json();
      badge.textContent = count;
      badge.hidden = count === 0;
      if (changed) {
        changed.firstElementChild.hidden = count === Number(changed.dataset.changed);
      }
    } catch {
      // No connection now: try again next time.
    }
  };
  const timer = setInterval(ask, 15000);
  ask();
}
