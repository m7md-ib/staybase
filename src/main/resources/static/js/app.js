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
