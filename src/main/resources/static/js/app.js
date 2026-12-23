// Prevents double submission. Buttons are restored when the browser returns to a cached page.
document.addEventListener("submit", (event) => {
  // After the form data is collected: a disabled button would not send its own value.
  setTimeout(() => event.target.querySelectorAll("button").forEach((button) => (button.disabled = true)));
});
window.addEventListener("pageshow", () => {
  document.querySelectorAll("button:disabled").forEach((button) => (button.disabled = false));
});
