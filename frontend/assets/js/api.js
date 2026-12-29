import { API_BASE } from "./config.js";

let csrfToken = null;
let csrfRequest = null;
let redirecting = false;
let knownRole = null;

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

function loginPath(role) {
  const normalized = String(role ?? "worker").toLowerCase();
  return `/${["worker", "employer", "admin"].includes(normalized) ? normalized : "worker"}-login.html`;
}

function redirectToLogin(role) {
  if (redirecting) return;
  const currentPath = `${window.location.pathname}${window.location.search}`;
  if (currentPath.endsWith("-login.html")) return;
  redirecting = true;
  const login = new URL(loginPath(role), window.location.origin);
  login.searchParams.set("expired", "1");
  if (currentPath.startsWith("/") && !currentPath.startsWith("//")) {
    login.searchParams.set("returnTo", currentPath);
  }
  window.location.replace(`${login.pathname}${login.search}`);
}

async function readCsrfToken(force = false) {
  if (force) csrfToken = null;
  if (csrfToken) return csrfToken;
  if (!csrfRequest) {
    csrfRequest = fetch(`${API_BASE}/auth/csrf`, {
      method: "GET",
      credentials: "same-origin",
      cache: "no-store",
      headers: { Accept: "application/json" },
    })
      .then(async (response) => {
        const payload = await response.json().catch(() => null);
        if (!response.ok || !payload?.token) {
          throw new Error(payload?.message ?? "The security token could not be loaded.");
        }
        csrfToken = payload.token;
        return csrfToken;
      })
      .finally(() => {
        csrfRequest = null;
      });
  }
  return csrfRequest;
}

function errorMessage(status, payload) {
  if (payload?.message) return payload.message;
  if (status === 401) return "Your session has expired. Sign in to continue.";
  if (status === 403) return "You are not allowed to perform this action.";
  if (status === 404) return "The requested information could not be found.";
  if (status === 409) return "This action conflicts with the latest account or listing state.";
  if (status >= 500) return "The service encountered an error. Please try again.";
  return "The request could not be completed.";
}

async function request(path, options = {}) {
  if (!path.startsWith("/") || path.startsWith("//")) {
    throw new Error("API paths must be relative to the same-origin API base.");
  }

  const { authRedirectRole, ...fetchOptions } = options;
  const method = (fetchOptions.method ?? "GET").toUpperCase();
  const headers = new Headers(fetchOptions.headers ?? {});
  headers.set("Accept", "application/json");

  let body = fetchOptions.body;
  if (body !== undefined && body !== null && !(body instanceof FormData) && typeof body !== "string") {
    headers.set("Content-Type", "application/json");
    body = JSON.stringify(body);
  }

  if (!SAFE_METHODS.has(method)) {
    headers.set("X-CSRF-TOKEN", await readCsrfToken());
  }

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...fetchOptions,
      method,
      headers,
      body,
      credentials: "same-origin",
      cache: "no-store",
    });
  } catch {
    const error = new Error("The service could not be reached. Check the connection and try again.");
    error.status = 0;
    throw error;
  }

  let payload = null;
  if (response.status !== 204) {
    const contentType = response.headers.get("content-type") ?? "";
    if (contentType.includes("application/json")) {
      payload = await response.json().catch(() => null);
    } else {
      payload = await response.text().catch(() => "");
    }
  }

  if (!response.ok) {
    const error = new Error(errorMessage(response.status, payload));
    error.status = response.status;
    error.code = payload?.code ?? "REQUEST_FAILED";
    error.fieldErrors = payload?.fieldErrors ?? [];

    if (response.status === 401) {
      const requiredRole = document.body.dataset.role ?? knownRole ?? authRedirectRole;
      if (requiredRole) redirectToLogin(requiredRole);
    } else if (response.status === 403) {
      csrfToken = null;
    }
    throw error;
  }

  if ([
    "/auth/sessions",
    "/auth/worker-registrations",
    "/auth/employer-registrations",
    "/auth/password",
    "/auth/password-recovery",
  ].includes(path)) {
    csrfToken = null;
  }
  if (path === "/auth/session" && method === "DELETE") csrfToken = null;

  if (path === "/auth/session" && payload?.role) {
    knownRole = String(payload.role).toLowerCase();
  }
  return payload;
}

function queryString(params = {}) {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (Array.isArray(value)) {
      value.forEach((item) => query.append(key, String(item)));
    } else if (value !== undefined && value !== null && value !== "") {
      query.set(key, String(value));
    }
  }
  const encoded = query.toString();
  return encoded ? `?${encoded}` : "";
}

async function saveProfile(path, data) {
  try {
    return await request(path, { method: "PUT", body: data });
  } catch (error) {
    if (error.status !== 404) throw error;
    return request(path, { method: "POST", body: data });
  }
}

function upload(path, file) {
  const formData = new FormData();
  formData.append("file", file);
  return request(path, { method: "POST", body: formData });
}

export const api = {
  listJobs: (filters = {}) => request(`/jobs${queryString(filters)}`),
  getJob: (id) => request(`/jobs/${encodeURIComponent(id)}`),

  listSavedJobs: () => request("/worker/saved-jobs"),
  saveJob: (id) => request(`/worker/saved-jobs/${encodeURIComponent(id)}`, { method: "PUT" }),
  unsaveJob: (id) => request(`/worker/saved-jobs/${encodeURIComponent(id)}`, { method: "DELETE" }),

  applyToJob: (id) => request(`/jobs/${encodeURIComponent(id)}/applications`, {
    method: "POST",
    authRedirectRole: "worker",
  }),
  listApplications: () => request("/worker/applications"),
  getApplication: (id) => request(`/worker/applications/${encodeURIComponent(id)}`),
  withdrawApplication: (id) => request(`/worker/applications/${encodeURIComponent(id)}/withdraw`, { method: "POST" }),

  getWorkerProfile: () => request("/worker/profile"),
  updateWorkerProfile: (data) => saveProfile("/worker/profile", data),
  uploadWorkerPhoto: (file) => {
    const formData = new FormData();
    formData.append("file", file);
    return request("/worker/profile/photo", { method: "PUT", body: formData });
  },
  deleteWorkerPhoto: () => request("/worker/profile/photo", { method: "DELETE" }),

  getEmployerProfile: () => request("/employer/profile"),
  updateEmployerProfile: (data) => saveProfile("/employer/profile", data),
  listEmployerJobs: (filters = {}) => request(`/employer/jobs${queryString(filters)}`),
  createJob: (data) => request("/employer/jobs", { method: "POST", body: data }),
  updateJob: (id, data) => request(`/employer/jobs/${encodeURIComponent(id)}`, { method: "PUT", body: data }),
  getEmployerJob: (id) => request(`/employer/jobs/${encodeURIComponent(id)}`),
  changeJobStatus: (id, status) => request(`/employer/jobs/${encodeURIComponent(id)}/status`, {
    method: "POST",
    body: { status },
  }),
  publishJob: (id) => request(`/employer/jobs/${encodeURIComponent(id)}/publication`, { method: "POST" }),
  archiveJob: (id) => request(`/employer/jobs/${encodeURIComponent(id)}`, { method: "DELETE" }),

  listApplicants: (jobId) => request(`/employer/jobs/${encodeURIComponent(jobId)}/applications`),
  getApplicant: (jobId, applicationId) => request(
    `/employer/jobs/${encodeURIComponent(jobId)}/applications/${encodeURIComponent(applicationId)}`,
  ),
  updateApplicationStatus: (jobId, applicationId, status, note = "") => request(
    `/employer/jobs/${encodeURIComponent(jobId)}/applications/${encodeURIComponent(applicationId)}`,
    { method: "PATCH", body: { status, ...(note ? { note } : {}) } },
  ),

  requestPhoneVerification: (phoneNumber) => request("/phone-verification/challenges", {
    method: "POST",
    body: { phoneNumber },
  }),
  confirmPhoneVerification: (challengeId, code) => request(
    `/phone-verification/challenges/${encodeURIComponent(challengeId)}/verify`,
    { method: "POST", body: { code } },
  ),
  submitIdentityVerification: (data) => request("/identity-verifications", { method: "POST", body: data }),
  listMyIdentityVerifications: () => request("/identity-verifications"),
  uploadIdentityEvidence: (requestId, file) => upload(
    `/identity-verifications/${encodeURIComponent(requestId)}/evidence`,
    file,
  ),
  deleteIdentityEvidence: (requestId, evidenceId) => request(
    `/identity-verifications/${encodeURIComponent(requestId)}/evidence/${encodeURIComponent(evidenceId)}`,
    { method: "DELETE" },
  ),

  listAdminUsers: async (filters = {}) => {
    const result = await request(`/admin/users${queryString(filters)}`);
    return result?.content ?? result;
  },
  getAdminUser: (userId) => request(`/admin/users/${encodeURIComponent(userId)}`),
  getAdminUserHistory: (userId) => request(`/admin/users/${encodeURIComponent(userId)}/history`),
  getAdminProfile: (role, userId) => request(
    `/admin/profiles/${role === "WORKER" ? "workers" : "employers"}/${encodeURIComponent(userId)}`,
  ),
  listVerificationEvidence: (requestId) => request(
    `/admin/verification-requests/${encodeURIComponent(requestId)}/evidence`,
  ),
  createEvidenceAccessLink: (evidenceId, reason) => request(
    `/admin/verification-requests/evidence/${encodeURIComponent(evidenceId)}/access-link`,
    { method: "POST", body: { reason } },
  ),
  getVerificationHistory: (userId) => request(
    `/admin/verification-requests/history/${encodeURIComponent(userId)}`,
  ),
  listReports: () => request("/admin/reports"),
  listVerificationRequests: (role = "") => request(
    `/admin/verification-requests${queryString({ role, page: 0, size: 100 })}`,
  ),
  listModerationJobs: (queue = "needs-review") => request(`/admin/jobs${queryString({ queue })}`),
  getJobModerationHistory: (jobId) => request(
    `/admin/jobs/${encodeURIComponent(jobId)}/moderation-history`,
  ),
  getAdminStatistics: () => request("/admin/statistics"),
  submitReport: (data) => request("/reports", { method: "POST", body: data, authRedirectRole: "worker" }),
  listMyReports: () => request("/reports/mine"),
  updateAdminStatus: (type, id, status, metadata = {}) => {
    if (type === "verification") {
      return request(`/admin/verification-requests/${encodeURIComponent(id)}/decision`, {
        method: "POST",
        body: { status: status === "Approved" ? "VERIFIED" : "REJECTED", reason: metadata.reason },
      });
    }
    if (type === "user") {
      const action = status === "Suspended" ? "suspension" : "reinstatement";
      return request(`/admin/users/${encodeURIComponent(id)}/${action}`, {
        method: "POST",
        body: { reason: metadata.reason },
      });
    }
    if (type === "job") {
      return request(`/admin/jobs/${encodeURIComponent(id)}/moderation`, {
        method: "POST",
        body: {
          action: status.toLowerCase().includes("remove") ? "REMOVE" : "KEEP",
          reason: metadata.reason,
          suspendEmployer: status === "RemovedAndSuspended" || metadata.suspendEmployer === true,
        },
      });
    }
    if (type === "report") {
      return request(`/admin/reports/${encodeURIComponent(id)}/decision`, {
        method: "POST",
        body: { status: status.toUpperCase().replaceAll(" ", "_"), reason: metadata.reason },
      });
    }
    throw new Error("This action is not available.");
  },

  login: (phoneNumber, password, role) => request("/auth/sessions", {
    method: "POST",
    body: { phoneNumber, password, role: role.toUpperCase() },
  }),
  createDemoAccount: (role, password) => request("/demo/accounts", {
    method: "POST",
    body: { role: role.toUpperCase(), password },
  }),
  register: (role, data) => request(
    role.toLowerCase() === "worker" ? "/auth/worker-registrations" : "/auth/employer-registrations",
    { method: "POST", body: data },
  ),
  requestOtp: (phoneNumber, purpose) => request("/auth/otp-challenges", {
    method: "POST",
    body: { phoneNumber, purpose: purpose.toUpperCase() },
  }),
  verifyOtp: (challengeId, code) => request(
    `/auth/otp-challenges/${encodeURIComponent(challengeId)}/verify`,
    { method: "POST", body: { code } },
  ),
  recoverPassword: (verificationGrant, newPassword) => request("/auth/password-recovery", {
    method: "POST",
    body: { verificationGrant, newPassword },
  }),
  changePassword: (currentPassword, newPassword) => request("/auth/password", {
    method: "PUT",
    body: { currentPassword, newPassword },
  }),
  currentSession: () => request("/auth/session"),
  redirectToLogin,
  logout: async () => {
    try {
      return await request("/auth/session", { method: "DELETE" });
    } finally {
      csrfToken = null;
      knownRole = null;
    }
  },
};
