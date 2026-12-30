export function escapeHtml(value = "") {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character]);
}

export function formatMoney(min, max, currency = "INR", frequency = "month") {
  const formatter = new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency,
    maximumFractionDigits: 0,
  });
  const amount = max && max !== min
    ? `${formatter.format(min)}–${formatter.format(max)}`
    : formatter.format(min);
  return `${amount} / ${frequency}`;
}

export function statusClass(status = "") {
  const normalized = String(status).toLowerCase().replaceAll("_", " ");
  if (["active", "approved", "accepted", "verified", "resolved"].includes(normalized)) return "status-badge--success";
  if (["pending", "submitted", "shortlisted", "open", "pending review", "under review"].includes(normalized)) return "status-badge--pending";
  if (["rejected", "suspended", "removed", "expired"].includes(normalized)) return "status-badge--danger";
  if (["in review", "published"].includes(normalized)) return "status-badge--info";
  return "status-badge--neutral";
}

export function badge(status) {
  return `<span class="status-badge ${statusClass(status)}">${escapeHtml(status)}</span>`;
}

export function showToast(message, type = "info") {
  let region = document.querySelector(".toast-region");
  if (!region) {
    region = document.createElement("div");
    region.className = "toast-region";
    region.setAttribute("aria-live", "polite");
    region.setAttribute("aria-relevant", "additions");
    document.body.append(region);
  }
  const toast = document.createElement("div");
  toast.className = `toast toast--${type}`;
  toast.setAttribute("role", type === "error" ? "alert" : "status");
  toast.textContent = message;
  region.append(toast);
  window.setTimeout(() => toast.remove(), 4200);
}

export function setLoading(container, message = "Loading information…") {
  container.innerHTML = `<div class="loading-state" role="status"><span class="spinner" aria-hidden="true"></span><p>${escapeHtml(message)}</p></div>`;
}

export function setEmpty(container, title, message, actionHref = "", actionLabel = "") {
  container.innerHTML = `
    <div class="empty-state">
      <div class="empty-icon" aria-hidden="true">⌕</div>
      <h2>${escapeHtml(title)}</h2>
      <p>${escapeHtml(message)}</p>
      ${actionHref ? `<a class="btn btn-primary" href="${escapeHtml(actionHref)}">${escapeHtml(actionLabel)}</a>` : ""}
    </div>`;
}

export function setError(container, message, retry = null) {
  container.innerHTML = `
    <div class="error-state" role="alert">
      <div class="empty-icon" aria-hidden="true">!</div>
      <h2>We couldn’t load this right now</h2>
      <p>${escapeHtml(message)}</p>
      <button class="btn btn-secondary" type="button" data-retry>Try again</button>
    </div>`;
  if (retry) container.querySelector("[data-retry]")?.addEventListener("click", retry);
}

export function setButtonBusy(button, busy, busyText = "Please wait…") {
  if (busy) {
    button.dataset.originalText = button.textContent;
    button.textContent = busyText;
    button.disabled = true;
    button.setAttribute("aria-busy", "true");
  } else {
    button.textContent = button.dataset.originalText ?? button.textContent;
    button.disabled = false;
    button.removeAttribute("aria-busy");
  }
}
