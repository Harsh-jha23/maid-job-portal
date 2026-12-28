import { api } from "./api.js";

const publicLinks = [
  ["Home", "/index.html"],
  ["Find work", "/jobs.html"],
  ["How it works", "/how-it-works.html"],
  ["About", "/about.html"],
];

const roleLinks = {
  worker: [
    ["Overview", "/worker-dashboard.html"],
    ["Browse jobs", "/worker-browse-jobs.html"],
    ["Saved jobs", "/worker-saved-jobs.html"],
    ["Applications", "/worker-applications.html"],
    ["My profile", "/worker-profile.html"],
    ["Verification", "/worker-verification.html"],
    ["Account security", "/account-security.html?role=worker"],
  ],
  employer: [
    ["Overview", "/employer-dashboard.html"],
    ["Manage jobs", "/employer-manage-jobs.html"],
    ["Applicants", "/employer-applicants.html"],
    ["Applications", "/employer-applications.html"],
    ["My profile", "/employer-profile.html"],
    ["Verification", "/employer-verification.html"],
    ["Account security", "/account-security.html?role=employer"],
  ],
  admin: [
    ["Overview", "/admin-dashboard.html"],
    ["Users", "/admin-users.html"],
    ["Job moderation", "/admin-job-moderation.html"],
    ["Verification", "/admin-verification-review.html"],
    ["Reports", "/admin-reports.html"],
    ["Account security", "/account-security.html?role=admin"],
  ],
};

function currentPath() {
  return window.location.pathname.replace(/\/+$/, "") || "/index.html";
}

function linkMarkup([label, href], activePath) {
  const linkPath = new URL(href, window.location.origin).pathname;
  const active = activePath === linkPath ? ' aria-current="page"' : "";
  return `<a href="${href}"${active}>${label}</a>`;
}

function mountHeader() {
  const mount = document.querySelector("[data-site-header]");
  if (!mount) return;
  const activePath = currentPath();
  const publicNav = publicLinks.map((link) => linkMarkup(link, activePath)).join("");
  mount.innerHTML = `
    <a class="skip-link" href="#main-content">Skip to main content</a>
    <header class="site-header">
      <div class="container header-inner">
        <a class="brand" href="/index.html" aria-label="Saathi home">
          <span class="brand-mark" aria-hidden="true">S</span>
          <span>Saathi<small>Work with dignity</small></span>
        </a>
        <nav class="primary-nav" id="primary-navigation" aria-label="Main navigation">${publicNav}</nav>
        <div class="header-actions">
          <a class="login-link" href="/worker-login.html">Sign in</a>
          <a class="btn btn-primary" href="/employer-register.html">Hire a helper</a>
          <button class="nav-toggle" type="button" aria-expanded="false" aria-controls="primary-navigation" aria-label="Open navigation menu">☰</button>
        </div>
      </div>
    </header>`;

  const toggle = mount.querySelector(".nav-toggle");
  const nav = mount.querySelector(".primary-nav");
  toggle?.addEventListener("click", () => {
    const open = toggle.getAttribute("aria-expanded") !== "true";
    toggle.setAttribute("aria-expanded", String(open));
    toggle.setAttribute("aria-label", open ? "Close navigation menu" : "Open navigation menu");
    nav?.setAttribute("data-open", String(open));
  });

}

function showSignedInHeader(session) {
  const mount = document.querySelector("[data-site-header]");
  const actions = mount?.querySelector(".header-actions");
  const login = actions?.querySelector(".login-link");
  if (!actions || !login || !session?.role) return;
  const role = String(session.role).toLowerCase();
  document.documentElement.dataset.sessionRole = role;
  login.textContent = `Signed in · ${role}`;
  login.href = `/${role}-dashboard.html`;
  if (actions.querySelector("[data-sign-out]")) return;
  const logout = document.createElement("button");
  logout.className = "btn btn-secondary";
  logout.type = "button";
  logout.dataset.signOut = "true";
  logout.textContent = "Sign out";
  logout.addEventListener("click", async () => {
    logout.disabled = true;
    try {
      await api.logout();
      window.location.replace("/index.html");
    } catch (error) {
      logout.disabled = false;
      logout.textContent = error.message || "Sign out failed";
    }
  });
  actions.insertBefore(logout, actions.querySelector(".nav-toggle"));
}

function mountRoleNav() {
  const role = document.body.dataset.role;
  const mount = document.querySelector("[data-role-nav]");
  if (!role || !mount || !roleLinks[role]) return;
  const activePath = currentPath();
  mount.innerHTML = `
    <nav class="role-nav" aria-label="${role[0].toUpperCase()}${role.slice(1)} workspace">
      <div class="container role-nav-inner">
        ${roleLinks[role].map((link) => linkMarkup(link, activePath)).join("")}
      </div>
    </nav>`;
}

function mountFooter() {
  const mount = document.querySelector("[data-site-footer]");
  if (!mount) return;
  mount.innerHTML = `
    <footer class="site-footer">
      <div class="container">
        <div class="footer-grid">
          <div>
            <a class="brand" href="/index.html"><span class="brand-mark" aria-hidden="true">S</span><span>Saathi<small>Work with dignity</small></span></a>
            <p class="footer-description">A more respectful way for households and domestic workers to find the right fit.</p>
          </div>
          <div><h2>Explore</h2><div class="footer-links"><a href="/jobs.html">Find work</a><a href="/how-it-works.html">How it works</a><a href="/about.html">About Saathi</a></div></div>
          <div><h2>Get started</h2><div class="footer-links"><a href="/worker-register.html">Join as a worker</a><a href="/employer-register.html">Hire a helper</a><a href="/contact.html">Contact</a></div></div>
        </div>
        <div class="footer-bottom"><span>© ${new Date().getFullYear()} Saathi</span><span>Privacy-minded by design · Never share a full home address publicly</span></div>
      </div>
    </footer>`;
}

export async function mountShell() {
  const pageRequiresAuth = document.body.dataset.requiresAuth === "true";
  const roleHint = new URLSearchParams(window.location.search).get("role")?.toLowerCase();
  if (pageRequiresAuth && !document.body.dataset.role && roleLinks[roleHint]) {
    document.body.dataset.role = roleHint;
  }
  mountHeader();
  mountRoleNav();
  mountFooter();
  const expectedRole = document.body.dataset.role?.toUpperCase();
  const requiresAuth = Boolean(expectedRole || pageRequiresAuth);
  try {
    const session = await api.currentSession();
    showSignedInHeader(session);
    if (pageRequiresAuth && !document.body.dataset.role && roleLinks[String(session.role).toLowerCase()]) {
      document.body.dataset.role = String(session.role).toLowerCase();
      mountRoleNav();
    }
    if (expectedRole && String(session.role).toUpperCase() !== expectedRole) {
      window.location.replace(`/${String(session.role).toLowerCase()}-dashboard.html`);
      return false;
    }
    return true;
  } catch (error) {
    if (error.status === 401) {
      if (requiresAuth) api.redirectToLogin(expectedRole ?? "worker");
      return false;
    }
    // Let each page's API-backed view show its own retry/error state if the service is down.
    return !requiresAuth;
  }
}

\n