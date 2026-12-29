import { api } from "./api.js";
import {
  badge,
  escapeHtml,
  formatMoney,
  setEmpty,
  setError,
  setLoading,
  showToast,
} from "./ui.js";

let activeFilters = {};
let searchFilters = {};
let savedJobIds = new Set();

function isSyntheticDemoLoginId(phoneNumber) {
  return typeof phoneNumber === "string"
    && (phoneNumber.startsWith("+1555") || phoneNumber.startsWith("+1202555"));
}

function jobCard(job) {
  const saved = document.body.dataset.page === "saved-jobs" || savedJobIds.has(job.id);
  const showSave = document.body.dataset.role === "worker"
    || document.body.dataset.page === "job-details";
  const accommodation = job.accommodationProvided ?? job.accommodation;
  const food = job.foodProvided ?? job.food;
  return `
    <article class="job-card" data-job-id="${escapeHtml(job.id)}">
      <div class="job-card-top">
        <div>
          <h2 class="job-title"><a href="/job-details.html" data-job-link="${escapeHtml(job.id)}">${escapeHtml(job.title)}</a></h2>
          <div class="employer-line">${escapeHtml(job.employer)}</div>
        </div>
        <div class="salary">${formatMoney(job.salaryMin, job.salaryMax, job.currency, job.frequency)}</div>
      </div>
      <p class="job-location">⌖ ${escapeHtml(job.locality)}, ${escapeHtml(job.city)} · ${escapeHtml(job.postalCode)}</p>
      <p class="job-description">${escapeHtml(job.description)}</p>
      <div class="job-card-bottom">
        <div class="job-meta">
          <span class="meta-chip">${escapeHtml(job.category)}</span>
          <span class="meta-chip">${escapeHtml(job.hours)}</span>
          <span class="meta-chip">${escapeHtml(job.schedule)}</span>
          <span class="meta-chip">${accommodation ? "Accommodation available" : "No accommodation"}</span>
          ${food ? '<span class="meta-chip">Food provided</span>' : ""}
        </div>
        <div class="job-actions">
          ${showSave ? `<button class="icon-btn" type="button" data-save-job="${escapeHtml(job.id)}" aria-label="${saved ? "Remove saved job" : "Save job"}" aria-pressed="${saved ? "true" : "false"}">♡</button>` : ""}
          <a class="btn btn-primary btn-small" href="/job-details.html" data-job-link="${escapeHtml(job.id)}">View details</a>
        </div>
      </div>
    </article>`;
}

async function renderJobs(filters = activeFilters) {
  const list = document.querySelector("[data-job-list]");
  if (!list) return;
  setLoading(list, "Finding opportunities that fit…");
  try {
    if (document.body.dataset.role === "worker") await refreshSavedJobIds();
    const response = await api.listJobs({ sort: "NEWEST", page: 0, size: 10, ...filters });
    const results = Array.isArray(response) ? response : (response?.content ?? []);
    const pagination = Array.isArray(response) ? null : response;
    const pageResults = document.body.dataset.page === "worker-dashboard" ? results.slice(0, 2) : results;
    const count = document.querySelector("[data-results-count]");
    const total = pagination?.totalElements ?? results.length;
    if (count) count.textContent = `${total} ${total === 1 ? "opportunity" : "opportunities"}`;
    if (!pageResults?.length) {
      setEmpty(list, "No matching jobs yet", "Try changing the location or filters to see more opportunities.", "/jobs.html", "Clear search");
      renderJobPagination(null);
      return;
    }
    list.innerHTML = pageResults.map(jobCard).join("");
    bindJobLinks(list);
    renderJobPagination(pagination);
  } catch (error) {
    setError(list, error.message, () => renderJobs(filters));
  }
}

function renderJobPagination(page) {
  const target = document.querySelector("[data-job-pagination]");
  if (!target) return;
  if (!page || page.totalPages <= 1) {
    target.innerHTML = "";
    return;
  }
  const current = page.number;
  target.innerHTML = `<button type="button" class="btn btn-secondary btn-small" data-job-page="${current - 1}" ${current <= 0 ? "disabled" : ""}>Previous</button><span>Page ${current + 1} of ${page.totalPages}</span><button type="button" class="btn btn-secondary btn-small" data-job-page="${current + 1}" ${current + 1 >= page.totalPages ? "disabled" : ""}>Next</button>`;
}

async function renderSavedJobs() {
  const list = document.querySelector("[data-saved-jobs]");
  if (!list) return;
  setLoading(list);
  try {
    const results = await api.listSavedJobs();
    savedJobIds = new Set(results.map((job) => job.id));
    if (!results?.length) {
      setEmpty(list, "No saved jobs yet", "Save opportunities you like and compare them here.", "/worker-browse-jobs.html", "Browse jobs");
      return;
    }
    list.innerHTML = results.map(jobCard).join("");
    bindJobLinks(list);
  } catch (error) {
    setError(list, error.message, renderSavedJobs);
  }
}

async function renderJobDetails() {
  const target = document.querySelector("[data-job-detail]");
  if (!target) return;
    const selectedId = sessionStorage.getItem("saathi:selected-job") ?? "";
    if (!selectedId) {
      setEmpty(target, "Choose a job to view", "Open a listing from search results to see its complete details.", "/jobs.html", "Browse jobs");
      return;
    }
  setLoading(target, "Loading job details…");
  try {
    if (document.body.dataset.role === "worker") await refreshSavedJobIds();
    const job = await api.getJob(selectedId);
    if (!job) {
      setEmpty(target, "This job is no longer available", "Browse current openings to find another opportunity.", "/jobs.html", "Browse jobs");
      return;
    }
    target.innerHTML = `
      <div class="breadcrumb"><a href="/jobs.html">Find work</a> / Job details</div>
      <div class="page-heading"><div><span class="eyebrow">${escapeHtml(job.category)} opportunity</span><h1>${escapeHtml(job.title)}</h1><p>${escapeHtml(job.employer)} · ${escapeHtml(job.locality)}, ${escapeHtml(job.city)}</p></div>${badge("Active")}</div>
      <div class="job-detail-grid">
        <div class="card">
          <div class="job-detail-section job-detail-section--first"><h2>About this role</h2><p>${escapeHtml(job.description)}</p></div>
          <div class="job-detail-section"><h2>What you’ll do</h2><ul>${(job.duties ?? []).map((duty) => `<li>${escapeHtml(duty)}</li>`).join("")}</ul></div>
          <div class="job-detail-section"><h2>Experience</h2><p>${escapeHtml(job.experienceRequirements ?? "Discuss experience expectations with the employer.")}</p></div>
          <div class="job-detail-section"><h2>Working together</h2><p>Discuss expectations, breaks, and household routines with the employer before accepting a role. A respectful workplace starts with clear communication.</p></div>
          <div class="job-detail-section"><h2>Location</h2><p>${escapeHtml(job.locality)}, ${escapeHtml(job.city)} · PIN ${escapeHtml(job.postalCode)}</p><p class="small muted">For privacy, a complete home address is not shown on public listings.</p></div>
        </div>
        <aside class="job-detail-aside">
          <div class="card"><div class="job-facts">
            <div class="job-fact"><span>Pay</span><strong>${formatMoney(job.salaryMin, job.salaryMax, job.currency, job.frequency)}</strong></div>
            <div class="job-fact"><span>Schedule</span><strong>${escapeHtml(job.hours)} · ${escapeHtml(job.schedule)}</strong></div>
            <div class="job-fact"><span>Working days</span><strong>${escapeHtml(job.workingDays ?? "")}</strong></div>
            <div class="job-fact"><span>Weekly rest</span><strong>${escapeHtml(job.weeklyRestDays ?? "")}</strong></div>
            <div class="job-fact"><span>Vacancies</span><strong>${escapeHtml(job.vacancies ?? 1)}</strong></div>
            <div class="job-fact"><span>Preferred joining date</span><strong>${escapeHtml(job.preferredJoiningDate ?? "")}</strong></div>
            <div class="job-fact"><span>Accommodation</span><strong>${(job.accommodationProvided ?? job.accommodation) ? "Available" : "Not provided"}</strong></div>
            <div class="job-fact"><span>Meals</span><strong>${(job.foodProvided ?? job.food) ? "Provided" : "Not provided"}</strong></div>
          </div><hr class="divider"><button class="btn btn-primary btn-block" type="button" data-apply-job="${escapeHtml(job.id)}">Apply for this job</button>${document.documentElement.dataset.sessionRole === "worker" ? `<button class="btn btn-secondary btn-block mt-9" type="button" data-save-job="${escapeHtml(job.id)}" aria-pressed="${savedJobIds.has(job.id)}">♡ ${savedJobIds.has(job.id) ? "Saved" : "Save job"}</button>` : ""}</div>
          <div class="notice-card notice-card--green"><h3>Your safety matters</h3><p>Never pay a fee to apply. Meet and discuss job expectations safely before sharing private information.</p><a class="text-link" href="/contact.html?jobId=${encodeURIComponent(job.id)}">Report this listing or raise a complaint →</a></div>
        </aside>
      </div>`;
    bindJobLinks(target);
  } catch (error) {
    setError(target, error.message, renderJobDetails);
  }
}

async function renderApplications() {
  const target = document.querySelector("[data-applications]");
  if (!target) return;
  setLoading(target);
  try {
    const rawRows = await api.listApplications();
    const rows = rawRows.map((row) => ({
      ...row,
      jobId: row.jobId ?? row.job?.id,
      employer: row.employer ?? "Employer",
      date: row.date ?? (row.appliedAt ? new Date(row.appliedAt).toLocaleDateString() : ""),
      status: String(row.status ?? "PENDING").toUpperCase() === "SUBMITTED"
        ? "PENDING"
        : String(row.status ?? "PENDING").toUpperCase(),
    }));
    const filter = document.querySelector("#application-filter")?.value ?? "ALL";
    const filteredRows = filter === "ALL" ? rows : rows.filter((row) => row.status === filter);
    if (!filteredRows.length) {
      setEmpty(target, "No applications yet", "When you apply to a job, its progress will appear here.", "/worker-browse-jobs.html", "Browse jobs");
      return;
    }
    target.innerHTML = `<div class="table-card"><div class="table-wrap"><table><caption class="visually-hidden">Your job applications</caption><thead><tr><th>Job</th><th>Employer</th><th>Applied</th><th>Status</th><th>Status updated</th><th>Actions</th></tr></thead><tbody>${filteredRows.map((row) => `<tr><td><strong>${escapeHtml(row.title)}</strong></td><td>${escapeHtml(row.employer)}</td><td>${escapeHtml(row.date)}</td><td>${badge(row.status)}</td><td>${escapeHtml(row.statusChangedAt ? new Date(row.statusChangedAt).toLocaleDateString() : "—")}</td><td><div class="table-actions"><button class="btn btn-secondary btn-small" type="button" data-application-details="${escapeHtml(row.id)}">Details</button><a class="btn btn-secondary btn-small" href="/job-details.html" data-job-link="${escapeHtml(row.jobId)}">View job</a>${["PENDING", "SHORTLISTED"].includes(row.status) ? `<button class="btn btn-secondary btn-small" type="button" data-withdraw-application="${escapeHtml(row.id)}">Withdraw</button>` : ""}</div></td></tr>`).join("")}</tbody></table></div></div>`;
    bindJobLinks(target);
  } catch (error) {
    setError(target, error.message, renderApplications);
  }
}

async function refreshSavedJobIds() {
  try {
    const saved = await api.listSavedJobs();
    savedJobIds = new Set(saved.map((job) => job.id));
  } catch {
    savedJobIds = new Set();
  }
}

function bindJobLinks(scope = document) {
  scope.querySelectorAll("[data-job-link]").forEach((link) => {
    link.addEventListener("click", () => sessionStorage.setItem("saathi:selected-job", link.dataset.jobLink));
  });
}

function bindJobActions() {
  document.addEventListener("click", async (event) => {
    const applicationDetails = event.target.closest("[data-application-details]");
    const withdrawButton = event.target.closest("[data-withdraw-application]");
    const applicantDetails = event.target.closest("[data-applicant-details]");
    const applicationStatus = event.target.closest("[data-application-status]");
    const saveButton = event.target.closest("[data-save-job]");
    const applyButton = event.target.closest("[data-apply-job]");
    if (applicationDetails) {
      try {
        await showWorkerApplication(applicationDetails.dataset.applicationDetails);
      } catch (error) {
        showToast(error.message || "Application details could not be loaded.", "error");
      }
      return;
    }
    if (withdrawButton) {
      try {
        await api.withdrawApplication(withdrawButton.dataset.withdrawApplication);
        showToast("Application withdrawn.", "success");
        await renderApplications();
      } catch (error) {
        showToast(error.message || "The application could not be withdrawn.", "error");
      }
      return;
    }
    if (applicantDetails) {
      const row = applicantDetails.closest("tr");
      try {
        await showEmployerApplicant(row.dataset.jobId, row.dataset.resourceId);
      } catch (error) {
        showToast(error.message || "Applicant profile could not be loaded.", "error");
      }
      return;
    }
    if (applicationStatus) {
      const row = applicationStatus.closest("tr");
      try {
        await api.updateApplicationStatus(
          row.dataset.jobId,
          row.dataset.resourceId,
          applicationStatus.dataset.applicationStatus,
        );
        showToast(`Application ${applicationStatus.dataset.applicationStatus.toLowerCase()}.`, "success");
        await renderApplicantsForJob(row.dataset.jobId);
      } catch (error) {
        showToast(error.message || "Application status could not be updated.", "error");
      }
      return;
    }
    if (saveButton) {
      const id = saveButton.dataset.saveJob;
      const saved = saveButton.getAttribute("aria-pressed") === "true";
      try {
        if (saved) await api.unsaveJob(id);
        else await api.saveJob(id);
        if (saved) savedJobIds.delete(id);
        else savedJobIds.add(id);
        saveButton.setAttribute("aria-pressed", String(!saved));
        saveButton.setAttribute("aria-label", saved ? "Save job" : "Remove saved job");
        if (document.body.dataset.page === "job-details") {
          saveButton.textContent = saved ? "♡ Save job" : "♡ Saved";
        }
        if (document.body.dataset.page === "saved-jobs" && saved) {
          saveButton.closest(".job-card")?.remove();
          if (!document.querySelector(".job-card")) renderSavedJobs();
        }
        showToast(saved ? "Removed from saved jobs." : "Added to saved jobs.", "success");
      } catch (error) {
        showToast(error.message, "error");
      }
    }
    if (applyButton) {
      try {
        const result = await api.applyToJob(applyButton.dataset.applyJob);
        if (result?.conflict) {
          showToast("You have already applied to this job.", "info");
          return;
        }
        applyButton.disabled = true;
        applyButton.textContent = "Application submitted";
        showToast("Your application has been submitted.", "success");
      } catch (error) {
        showToast(error.message, "error");
      }
    }
  });
}

async function renderTableRows(selector, load, render, emptyMessage = "Nothing to review right now.") {
  const body = document.querySelector(selector);
  if (!body) return;
  body.innerHTML = `<tr><td colspan="8"><span class="spinner" aria-hidden="true"></span><span class="visually-hidden">Loading</span></td></tr>`;
  try {
    const rows = await load();
    body.innerHTML = rows.length
      ? rows.map(render).join("")
      : `<tr><td colspan="8">${escapeHtml(emptyMessage)}</td></tr>`;
  } catch (error) {
    body.innerHTML = `<tr><td colspan="8">${escapeHtml(error.message)}</td></tr>`;
  }
}

function renderEmployerJob(job) {
  const status = String(job.status ?? "DRAFT").toUpperCase();
  const salary = job.salary ?? formatMoney(job.salaryMin, job.salaryMax, job.currency ?? "INR", String(job.frequency ?? job.paymentFrequency ?? "MONTHLY").toLowerCase());
  const posted = job.posted ?? (job.createdAt ? new Date(job.createdAt).toLocaleDateString() : "—");
  const applicants = job.applicants ?? job.applicantCount ?? 0;
  const statusAction = status === "DRAFT"
    ? `<button class="btn btn-primary btn-small" type="button" data-job-status="ACTIVE">Publish</button>`
    : status === "ACTIVE"
      ? `<button class="btn btn-secondary btn-small" type="button" data-job-status="PAUSED">Pause</button><button class="btn btn-secondary btn-small" type="button" data-job-status="FILLED">Mark filled</button>`
      : ["PAUSED", "EXPIRED"].includes(status)
        ? `<button class="btn btn-primary btn-small" type="button" data-job-status="ACTIVE">Reopen</button>`
        : "";
  const applicantLink = ["ACTIVE", "PAUSED", "FILLED", "EXPIRED"].includes(status)
    ? `<a class="btn btn-secondary btn-small" href="/employer-applicants.html" data-applicant-job="${escapeHtml(job.id)}">Applicants (${escapeHtml(applicants)})</a>` : "";
  const archive = status === "ARCHIVED" ? "" : `<button class="btn btn-secondary btn-small" type="button" data-job-archive>Archive</button>`;
  const edit = ["ARCHIVED", "FILLED"].includes(status) ? "" : `<a class="btn btn-secondary btn-small" href="/employer-edit-job.html" data-edit-job="${escapeHtml(job.id)}">Edit</a>`;
  return `<tr data-resource-type="job-posting" data-resource-id="${escapeHtml(job.id)}"><td><strong>${escapeHtml(job.title)}</strong><small class="muted-subline">${escapeHtml(job.locality ?? "")}, ${escapeHtml(job.city)} · Posted ${escapeHtml(posted)}</small></td><td>${escapeHtml(salary)}</td><td>${escapeHtml(applicants)}</td><td>${badge(status)}</td><td><div class="table-actions">${edit}${applicantLink}${statusAction}${archive}</div></td></tr>`;
}

function renderApplicant(person) {
  const name = person.name ?? person.workerName ?? "Worker";
  const applied = person.applied ?? (person.appliedAt ? new Date(person.appliedAt).toLocaleDateString() : "");
  const location = [person.city, person.locality].filter(Boolean).join(" · ") || person.experience || "—";
  const rawStatus = String(person.status ?? "PENDING").toUpperCase();
  const status = rawStatus === "SUBMITTED" ? "PENDING" : rawStatus;
  const actions = status === "PENDING"
    ? `<button class="btn btn-secondary btn-small" type="button" data-application-status="SHORTLISTED">Shortlist</button><button class="btn btn-primary btn-small" type="button" data-application-status="ACCEPTED">Accept</button><button class="btn btn-secondary btn-small" type="button" data-application-status="REJECTED">Reject</button>`
    : status === "SHORTLISTED"
      ? `<button class="btn btn-primary btn-small" type="button" data-application-status="ACCEPTED">Accept</button><button class="btn btn-secondary btn-small" type="button" data-application-status="REJECTED">Reject</button>`
      : `<span class="small muted">No further actions</span>`;
  return `<tr data-resource-type="applicant" data-resource-id="${escapeHtml(person.id)}" data-job-id="${escapeHtml(person.jobId)}"><td><strong>${escapeHtml(name)}</strong></td><td>${escapeHtml(location)}</td><td>${escapeHtml(applied)}</td><td>${badge(status)}</td><td><div class="table-actions"><button class="btn btn-secondary btn-small" type="button" data-applicant-details>Profile & history</button>${actions}</div></td></tr>`;
}

function applicationHistoryMarkup(history = []) {
  if (!history.length) return `<p class="muted">No status history is available.</p>`;
  return `<ol class="application-history">${history.map((event) => `<li><strong>${escapeHtml(event.status)}</strong><span>${escapeHtml(new Date(event.changedAt).toLocaleString())} · ${escapeHtml(event.actorRole)}</span>${event.note ? `<p>${escapeHtml(event.note)}</p>` : ""}</li>`).join("")}</ol>`;
}

function showDialog(title, body) {
  const dialog = document.createElement("dialog");
  dialog.className = "application-detail-dialog";
  dialog.innerHTML = `<div class="form-card"><button class="btn btn-secondary btn-small" type="button" data-close-dialog>Close</button><h2>${escapeHtml(title)}</h2>${body}</div>`;
  dialog.addEventListener("click", (event) => {
    if (event.target.closest("[data-close-dialog]")) dialog.close();
  });
  dialog.addEventListener("close", () => dialog.remove(), { once: true });
  document.body.append(dialog);
  dialog.showModal();
}

async function showWorkerApplication(applicationId) {
  const detail = await api.getApplication(applicationId);
  if (!detail) throw new Error("Application details are unavailable.");
  const job = detail.job;
  showDialog("Application details", `
    <p><strong>${escapeHtml(detail.title)}</strong> · ${escapeHtml(detail.employer)}</p>
    <p>Status: ${badge(detail.status)} · Applied ${escapeHtml(new Date(detail.appliedAt).toLocaleString())}</p>
    <p>Last status change: ${escapeHtml(new Date(detail.statusChangedAt).toLocaleString())}</p>
    <section><h3>Job details</h3><p>${escapeHtml(job.description)}</p><p>${escapeHtml(job.locality)}, ${escapeHtml(job.city)} · ${escapeHtml(job.hours)} · ${escapeHtml(job.schedule)}</p><p>${escapeHtml(formatMoney(job.salaryMin, job.salaryMax, job.currency, job.frequency))}</p></section>
    <section><h3>Status history</h3>${applicationHistoryMarkup(detail.history)}</section>
  `);
}

async function showEmployerApplicant(jobId, applicationId) {
  const worker = await api.getApplicant(jobId, applicationId);
  if (!worker) throw new Error("Applicant profile is unavailable.");
  const values = (items) => items?.length ? items.map(escapeHtml).join(", ") : "Not provided";
  showDialog("Applicant profile", `
    <p><strong>${escapeHtml(worker.workerName)}</strong> · ${escapeHtml([worker.locality, worker.city, worker.state].filter(Boolean).join(", "))}</p>
    <p>Identity verification: <strong>${escapeHtml(worker.identityVerificationStatus)}</strong></p>
    <section><h3>Experience</h3><p>${escapeHtml(worker.experienceYears ?? "Not provided")} years</p><p>${escapeHtml(worker.experienceSummary ?? "No experience summary provided.")}</p></section>
    <section><h3>Skills & work</h3><p><strong>Skills:</strong> ${values(worker.skills)}</p><p><strong>Work categories:</strong> ${values(worker.categories)}</p><p><strong>Languages:</strong> ${values(worker.languages)}</p><p><strong>Working hours:</strong> ${escapeHtml(worker.workingHours ?? "Not provided")}</p><p><strong>Availability:</strong> ${escapeHtml(worker.availability ?? "Not provided")}</p><p>${escapeHtml(worker.skillsSummary ?? "")}</p></section>
    <section><h3>Application history</h3>${applicationHistoryMarkup(worker.history)}</section>
    <p class="small muted">Phone, exact address, date of birth, and identity documents are not shared here.</p>
  `);
}

function renderAdminUser(user) {
  const status = String(user.status ?? "").toUpperCase();
  const role = String(user.role ?? "").toUpperCase();
  const action = status === "SUSPENDED" ? "Active" : "Suspended";
  return `<tr data-resource-type="user" data-resource-id="${escapeHtml(user.id)}"><td><strong>${escapeHtml(user.displayName ?? user.name ?? "Account")}</strong><small class="muted-subline">${escapeHtml(user.id)}</small></td><td>${escapeHtml(role)}</td><td>${escapeHtml(user.maskedPhoneNumber ?? user.phone ?? "")}</td><td>${badge(status)}</td><td><div class="table-actions"><button class="btn btn-secondary btn-small" type="button" data-admin-view>View</button><button class="btn btn-secondary btn-small" type="button" data-admin-history>History</button><button class="btn btn-secondary btn-small" type="button" data-status-action="${action}">${action === "Active" ? "Reactivate" : "Suspend"}</button></div></td></tr>`;
}

function canonicalReportStatus(value) {
  const status = String(value ?? "OPEN").toUpperCase().replaceAll(" ", "_");
  return status === "UNDER_REVIEW" ? "IN_REVIEW" : status;
}

function renderReport(report) {
  const status = canonicalReportStatus(report.status);
  const open = status === "OPEN" || status === "IN_REVIEW";
  const review = status === "OPEN"
    ? `<button class="btn btn-secondary btn-small" type="button" data-status-action="In review">Start review</button>`
    : "";
  const targetAction = report.userId
    ? `<button class="btn btn-secondary btn-small" type="button" data-report-user="${escapeHtml(report.userId)}">View account</button>`
    : report.jobId ? `<a class="btn btn-secondary btn-small" href="/admin-job-moderation.html">Moderate job</a>` : "";
  return `<tr data-resource-type="report" data-resource-id="${escapeHtml(report.id)}" data-target-user-id="${escapeHtml(report.userId ?? "")}"><td><strong>${escapeHtml(String(report.id).slice(0, 8))}</strong><small class="muted-subline">${escapeHtml(report.category ?? "")}</small></td><td>${escapeHtml(report.subject ?? "Reported item")}</td><td>${escapeHtml(report.description ?? report.reason ?? "")}</td><td>${escapeHtml(report.createdAt ? new Date(report.createdAt).toLocaleString() : report.received ?? "")}</td><td>${badge(status)}</td><td>${open ? `<div class="table-actions">${targetAction}${review}<button class="btn btn-secondary btn-small" type="button" data-status-action="Dismissed">Dismiss</button><button class="btn btn-primary btn-small" type="button" data-status-action="Resolved">Resolve</button></div>` : escapeHtml(report.resolutionReason ?? "")}</td></tr>`;
}

function renderMyReport(report) {
  return `<tr><td>${escapeHtml(String(report.id).slice(0, 8))}</td><td>${escapeHtml(report.subject ?? "Platform complaint")}</td><td>${escapeHtml(report.createdAt ? new Date(report.createdAt).toLocaleDateString() : "")}</td><td>${badge(report.status)}</td><td>${escapeHtml(report.resolutionReason ?? (["OPEN", "IN_REVIEW"].includes(String(report.status).toUpperCase()) ? "Awaiting review" : "Closed"))}</td></tr>`;
}

function renderVerification(request) {
  const rawStatus = String(request.status ?? "PENDING").toUpperCase().replaceAll(" ", "_");
  const status = rawStatus === "PENDING_REVIEW" ? "PENDING" : rawStatus;
  const submitted = request.createdAt ? new Date(request.createdAt).toLocaleDateString() : request.submitted;
  const actions = status === "PENDING"
    ? `<div class="table-actions"><button class="btn btn-secondary btn-small" type="button" data-review-evidence>Evidence</button><button class="btn btn-secondary btn-small" type="button" data-status-action="Rejected">Reject</button><button class="btn btn-primary btn-small" type="button" data-status-action="Approved">Approve</button></div>`
    : "";
  return `<tr data-resource-type="verification" data-resource-id="${escapeHtml(request.id)}" data-user-id="${escapeHtml(request.userId)}"><td><strong>${escapeHtml(request.name ?? request.displayName ?? `Account ${String(request.userId).slice(0, 8)}`)}</strong><small class="muted-subline">${escapeHtml(request.purpose ?? "")}</small></td><td>${escapeHtml(request.role)}</td><td>${escapeHtml(submitted ?? "")}</td><td>${badge(status)}</td><td>${actions}</td></tr>`;
}

function renderModerationJob(job) {
  const removed = String(job.status ?? "").toUpperCase() === "REMOVED";
  const status = job.status ?? job.reviewStatus ?? "NEEDS_REVIEW";
  return `<tr data-resource-type="job" data-resource-id="${escapeHtml(job.id)}"><td><strong>${escapeHtml(job.title)}</strong><small class="muted-subline">${escapeHtml(job.category)} · ${Number(job.openReports ?? 0)} open reports</small></td><td>${escapeHtml(job.employerName ?? job.employer ?? "Employer")}</td><td>${escapeHtml(job.locality)}, ${escapeHtml(job.city)}</td><td>${escapeHtml(job.createdAt ? new Date(job.createdAt).toLocaleDateString() : job.submitted ?? "")}</td><td>${badge(status)}</td><td><div class="table-actions">${removed ? "" : `<button class="btn btn-secondary btn-small" type="button" data-status-action="Removed">Remove</button><button class="btn btn-secondary btn-small" type="button" data-status-action="RemovedAndSuspended">Remove + suspend employer</button><button class="btn btn-primary btn-small" type="button" data-status-action="Approved">Keep listing</button>`}<button class="btn btn-secondary btn-small" type="button" data-job-history>History</button></div></td></tr>`;
}

async function renderWorkerProfileSummary() {
  const target = document.querySelector("[data-worker-profile-summary]");
  if (!target) return;
  try {
    const profile = await api.getWorkerProfile();
    const categories = profile.workCategories ?? profile.categories ?? [];
    const experience = profile.experienceSummary ?? profile.experience ?? "";
    const expectedSalary = profile.expectedSalary;
    target.innerHTML = `<div class="profile-detail-grid"><div class="profile-detail"><span>Preferred work</span><strong>${escapeHtml(categories.join(", ") || "Not added")}</strong></div><div class="profile-detail"><span>Work experience</span><strong>${escapeHtml(experience || (profile.experienceYears ? `${profile.experienceYears} years` : "Not added"))}</strong></div><div class="profile-detail"><span>Preferred location</span><strong>${escapeHtml(profile.city ?? "")} · ${escapeHtml(profile.locality ?? "")}</strong></div><div class="profile-detail"><span>Expected pay</span><strong>${escapeHtml(expectedSalary ? `₹${Number(expectedSalary).toLocaleString("en-IN")} / ${String(profile.paymentFrequency ?? "month").toLowerCase()}` : (profile.preferredSalary ?? "Not added"))}</strong></div></div>`;
  } catch {
    target.textContent = "Profile details are temporarily unavailable.";
  }
}

async function renderProfilePages() {
  const workerProfileHeader = document.querySelector("[data-worker-name]");
  const workerEditForm = document.querySelector('[data-form="worker-profile"]');
  const employerProfileForm = document.querySelector('[data-form="employer-profile"]');
  const employerName = document.querySelector("[data-employer-name]");
  const adminStats = document.querySelector("[data-admin-statistics]");

  if (workerProfileHeader || workerEditForm) {
    try {
      const profile = await api.getWorkerProfile();
      const fullName = profile.fullName ?? profile.name ?? "";
      if (workerProfileHeader) {
        workerProfileHeader.textContent = fullName;
        const initials = document.querySelector("[data-worker-initials]");
        if (initials) initials.textContent = fullName.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
        const subtitle = document.querySelector("[data-worker-subtitle]");
        if (subtitle) subtitle.textContent = `Worker · ${profile.city} · Member since June 2025`;
        const phoneStatus = document.querySelector("[data-phone-status]");
        if (phoneStatus) {
          const syntheticId = isSyntheticDemoLoginId(profile.phoneNumber);
          phoneStatus.textContent = syntheticId
            ? "Demo login ID—not a verified phone"
            : profile.phoneVerified ? "Phone verified" : "Phone not verified";
          phoneStatus.className = `status-badge ${syntheticId
            ? "status-badge--neutral"
            : profile.phoneVerified ? "status-badge--success" : "status-badge--pending"}`;
        }
        const identityStatus = document.querySelector("[data-identity-status]");
        if (identityStatus) {
          identityStatus.textContent = (profile.identityVerificationStatus ?? profile.identityStatus ?? "NOT_SUBMITTED").replaceAll("_", " ");
        }
        const progress = document.querySelector("[data-profile-completion]");
        if (progress) progress.value = profile.completionPercentage ?? 0;
        const photo = document.querySelector("[data-worker-photo]");
        if (photo && profile.photoUrl) {
          photo.src = profile.photoUrl;
          photo.hidden = false;
        }
      }
      const details = document.querySelector("[data-worker-profile-details]");
      if (details) {
        const categories = profile.workCategories ?? [];
        const skills = profile.skills ?? [];
        const languages = profile.languages ?? [];
        details.innerHTML = `<p><strong>Work categories:</strong> ${escapeHtml(categories.join(", ") || "Not provided")}</p><p><strong>Skills:</strong> ${escapeHtml(skills.join(", ") || "Not provided")}</p><p><strong>Experience:</strong> ${escapeHtml(profile.experienceSummary || (profile.experienceYears ? `${profile.experienceYears} years` : "Not provided"))}</p><p><strong>Languages:</strong> ${escapeHtml(languages.join(", ") || "Not provided")}</p>`;
      }
      if (workerEditForm) {
        const values = {
          fullName,
          dateOfBirth: profile.dateOfBirth,
          gender: profile.gender ?? "",
          city: profile.city,
          locality: profile.locality,
          state: profile.state,
          postalCode: profile.postalCode,
          preferredSalaryMin: profile.preferredSalaryMin,
          preferredSalaryMax: profile.preferredSalaryMax,
          expectedSalary: profile.expectedSalary,
          paymentFrequency: profile.paymentFrequency,
          experienceYears: profile.experienceYears,
          experienceSummary: profile.experienceSummary ?? profile.experience,
          skillsSummary: profile.skillsSummary,
          workingHours: profile.workingHours,
          availability: profile.availability,
          visibility: profile.visibility,
          preferredLocationsText: (profile.preferredLocations ?? [])
            .map((location) => location.city).filter(Boolean).join(", "),
        };
        for (const [name, value] of Object.entries(values)) {
          const input = workerEditForm.elements.namedItem(name);
          if (input && value !== undefined && value !== null) input.value = value;
        }
        for (const name of ["workCategories", "skills", "languages"]) {
          const field = workerEditForm.elements.namedItem(name);
          const selected = profile[name] ?? profile.categories ?? [];
          if (field?.options) [...field.options].forEach((option) => {
            option.selected = selected.includes(option.value);
          });
        }
      }
      document.querySelectorAll("[data-profile-loading]").forEach((element) => { element.hidden = true; });
    } catch {
      if (workerProfileHeader) workerProfileHeader.textContent = "Profile unavailable";
      document.querySelectorAll("[data-profile-loading]").forEach((element) => {
        element.textContent = "Your profile could not be loaded. Refresh or try again.";
        element.hidden = false;
      });
    }
  }

  if (employerProfileForm || employerName) {
    try {
      const profile = await api.getEmployerProfile();
      if (employerName) employerName.textContent = profile.displayName;
      if (employerProfileForm) {
        const values = {
          displayName: profile.displayName,
          email: profile.email,
          description: profile.description,
          residentialAddress: profile.residentialAddress,
          city: profile.city,
          locality: profile.locality,
          state: profile.state,
          postalCode: profile.postalCode,
          propertyType: profile.propertyType,
          visibility: profile.visibility,
        };
        for (const [name, value] of Object.entries(values)) {
          const input = employerProfileForm.elements.namedItem(name);
          if (input && value !== undefined && value !== null) input.value = value;
        }
        const phone = employerProfileForm.querySelector("[data-profile-phone]");
        if (phone) phone.value = profile.phoneNumber ?? "";
        const progress = document.querySelector("[data-profile-completion]");
        if (progress) progress.value = profile.completionPercentage ?? 0;
      }
      document.querySelectorAll("[data-profile-loading]").forEach((element) => { element.hidden = true; });
    } catch {
      document.querySelectorAll("[data-profile-loading]").forEach((element) => {
        element.textContent = "Your employer profile could not be loaded. Refresh or try again.";
        element.hidden = false;
      });
    }
  }

  if (adminStats) {
    try {
      const stats = await api.getAdminStatistics();
      for (const [key, value] of Object.entries(stats)) {
        const target = adminStats.querySelector(`[data-stat="${key}"]`);
        if (target) target.textContent = new Intl.NumberFormat("en-IN").format(value);
      }
    } catch {
      adminStats.setAttribute("aria-label", "Platform statistics unavailable");
    }
  }
}

async function renderVerificationPages() {
  const phoneStatus = document.querySelector("[data-phone-status]");
  const identityStatus = document.querySelector("[data-identity-status]");
  const phoneInput = document.querySelector('[data-form="phone-verification"] [name="phoneNumber"]');
  const history = document.querySelector("[data-identity-history]");
  if (!phoneStatus && !identityStatus && !history) return;
  try {
    const role = document.body.dataset.role;
    const profile = role === "employer" ? await api.getEmployerProfile() : await api.getWorkerProfile();
    if (phoneStatus) {
      const syntheticId = isSyntheticDemoLoginId(profile.phoneNumber);
      phoneStatus.textContent = syntheticId
        ? "Demo login ID—not a verified phone"
        : profile.phoneVerified ? "Verified" : "Not verified";
      phoneStatus.className = `status-badge ${syntheticId
        ? "status-badge--neutral"
        : profile.phoneVerified ? "status-badge--success" : "status-badge--pending"}`;
    }
    if (phoneInput) phoneInput.value = profile.phoneNumber ?? "";
    const requests = await api.listMyIdentityVerifications();
    const latest = requests[0];
    if (identityStatus) {
      const status = latest?.status ?? profile.identityVerificationStatus ?? "NOT_SUBMITTED";
      identityStatus.textContent = status.replaceAll("_", " ");
      identityStatus.className = `status-badge ${status === "VERIFIED" ? "status-badge--success" : status === "REJECTED" ? "status-badge--danger" : status === "PENDING" ? "status-badge--pending" : "status-badge--neutral"}`;
    }
    if (history && latest) {
      sessionStorage.setItem("saathi:identity-request-id", latest.id);
      history.innerHTML = `<p><strong>Status:</strong> ${escapeHtml(latest.status.replaceAll("_", " "))}</p><p class="small muted">${escapeHtml(latest.purpose)}</p>${latest.decisionReason ? `<p>${escapeHtml(latest.decisionReason)}</p>` : ""}`;
      const evidenceForm = document.querySelector('[data-form="verification-evidence"]');
      if (evidenceForm && latest.status === "PENDING") evidenceForm.hidden = false;
    }
  } catch {
    if (identityStatus) identityStatus.textContent = "Status unavailable";
    if (phoneStatus) phoneStatus.textContent = "Status unavailable";
  }
}

async function showAdminUser(row) {
  const userId = row?.dataset.resourceId;
  if (!userId) return;
  const account = await api.getAdminUser(userId);
  const profile = account?.role === "WORKER" || account?.role === "EMPLOYER"
    ? await api.getAdminProfile(account.role, userId)
    : null;
  const history = await api.getAdminUserHistory(userId);
  const details = account?.role === "WORKER"
    ? `<p><strong>Location:</strong> ${escapeHtml([profile?.locality, profile?.city, profile?.state].filter(Boolean).join(", ") || "Not provided")}</p><p><strong>Experience:</strong> ${escapeHtml(profile?.experienceSummary ?? "Not provided")}</p><p><strong>Skills:</strong> ${escapeHtml((profile?.skills ?? []).join(", ") || "Not provided")}</p><p><strong>Verification:</strong> ${escapeHtml(profile?.verificationStatus ?? profile?.identityVerificationStatus ?? "Not submitted")}</p>`
    : `<p><strong>Location:</strong> ${escapeHtml([profile?.locality, profile?.city, profile?.state].filter(Boolean).join(", ") || "Not provided")}</p><p><strong>About:</strong> ${escapeHtml(profile?.description ?? "Not provided")}</p><p><strong>Verification:</strong> ${escapeHtml(profile?.verificationStatus ?? "Not submitted")}</p>`;
  const historyMarkup = history.length
    ? `<ol class="application-history">${history.map((event) => `<li><strong>${escapeHtml(event.eventType)} ${escapeHtml(event.previousValue ? `${event.previousValue} → ` : "")}${escapeHtml(event.newValue ?? "")}</strong><span>${escapeHtml(new Date(event.occurredAt).toLocaleString())} · Admin ${escapeHtml(event.actorUserId)}</span><p>${escapeHtml(event.reason)}</p></li>`).join("")}</ol>`
    : `<p class="muted">No account history has been recorded.</p>`;
  showDialog("Authorized account information", `<p><strong>${escapeHtml(account.displayName ?? "Account")}</strong> · ${escapeHtml(account.role)} · ${escapeHtml(account.maskedPhoneNumber)}</p><p>Status: ${escapeHtml(account.status)} · Phone verified: ${account.phoneVerified ? "Yes" : "No"}</p>${details}<h3>Account history</h3>${historyMarkup}<p class="small muted">Private identity documents and exact residential information are not shown in this summary.</p>`);
}

async function showAdminHistory(row) {
  const events = await api.getAdminUserHistory(row.dataset.resourceId);
  const markup = events.length
    ? `<ol class="application-history">${events.map((event) => `<li><strong>${escapeHtml(event.eventType)} ${escapeHtml(event.previousValue ? `${event.previousValue} → ` : "")}${escapeHtml(event.newValue ?? "")}</strong><span>${escapeHtml(new Date(event.occurredAt).toLocaleString())} · Admin ${escapeHtml(event.actorUserId)}</span><p>${escapeHtml(event.reason)}</p></li>`).join("")}</ol>`
    : `<p class="muted">No account history has been recorded.</p>`;
  showDialog("Account history", markup);
}

async function showVerificationHistory(row) {
  const events = await api.getVerificationHistory(row.dataset.userId);
  const markup = events.length
    ? `<ol class="application-history">${events.map((event) => `<li><strong>${escapeHtml(event.status)}</strong><span>${escapeHtml(new Date(event.createdAt).toLocaleString())}${event.reviewerUserId ? ` · Reviewer ${escapeHtml(event.reviewerUserId)}` : ""}</span><p>${escapeHtml(event.decisionReason ?? event.purpose)}</p></li>`).join("")}</ol>`
    : `<p class="muted">No previous verification decisions.</p>`;
  showDialog("Verification history", markup);
}

async function showJobModerationHistory(row) {
  const events = await api.getJobModerationHistory(row.dataset.resourceId);
  const markup = events.length
    ? `<ol class="application-history">${events.map((event) => `<li><strong>${escapeHtml(event.action)}</strong><span>${escapeHtml(new Date(event.occurredAt).toLocaleString())} · Admin ${escapeHtml(event.administratorUserId)}</span><p>${escapeHtml(event.reason)}</p></li>`).join("")}</ol>`
    : `<p class="muted">No moderation actions have been recorded.</p>`;
  showDialog("Job moderation history", markup);
}

function renderDataTables() {
  if (document.querySelector("[data-employer-jobs]")) renderEmployerJobs();
  const selectedJobId = sessionStorage.getItem("saathi:employer-job-id") ?? "";
  const applicantJob = document.querySelector("#applicant-job");
  if (applicantJob) populateApplicantJobs(applicantJob, selectedJobId);
  else renderTableRows("[data-applicant-rows]", () => api.listApplicants(selectedJobId), renderApplicant);
  renderTableRows("[data-admin-users]", () => api.listAdminUsers(), renderAdminUser);
  renderTableRows("[data-report-rows]", filterReportsBySelection, renderReport);
  renderTableRows("[data-verification-rows]", () => api.listVerificationRequests(
    document.querySelector("#verification-role")?.value ?? "",
  ), renderVerification);
  renderTableRows("[data-moderation-jobs]", () => api.listModerationJobs(), renderModerationJob);
  const myReports = document.querySelector("[data-my-reports]");
  if (myReports && !document.documentElement.dataset.sessionRole) {
    myReports.innerHTML = `<tr><td colspan="5">Sign in to see report updates. <a href="/worker-login.html">Worker sign in</a> · <a href="/employer-login.html">Employer sign in</a></td></tr>`;
  } else {
    renderTableRows("[data-my-reports]", () => api.listMyReports(), renderMyReport, "No reports submitted yet.");
  }
  renderWorkerProfileSummary();
  renderProfilePages();
  renderVerificationPages();
  renderDashboardMetrics();
  window.addEventListener("saathi:verification-updated", renderVerificationPages);
}

function setDashboardStat(name, value, suffix = "") {
  const target = document.querySelector(`[data-dashboard-stat="${name}"]`);
  if (target) target.textContent = `${new Intl.NumberFormat("en-IN").format(value)}${suffix}`;
}

async function renderDashboardMetrics() {
  const page = document.body.dataset.page;
  if (page === "worker-dashboard") {
    try {
      const [profile, applications, savedJobs] = await Promise.all([
        api.getWorkerProfile(),
        api.listApplications(),
        api.listSavedJobs(),
      ]);
      const greeting = document.querySelector("[data-worker-name]");
      if (greeting) greeting.textContent = profile.fullName;
      setDashboardStat("applications", applications.length);
      setDashboardStat("savedJobs", savedJobs.length);
      setDashboardStat("profileCompletion", profile.completionPercentage, "%");
      const phoneStatus = document.querySelector("[data-dashboard-phone-status]");
      if (phoneStatus) {
        const syntheticId = isSyntheticDemoLoginId(profile.phoneNumber);
        const phoneLabel = document.querySelector("[data-dashboard-phone-label]");
        if (phoneLabel && syntheticId) phoneLabel.textContent = "Demo login ID";
        phoneStatus.textContent = syntheticId ? "Synthetic" : profile.phoneVerified ? "Verified" : "Not verified";
      }
    } catch (error) {
      showToast(error.message || "Your dashboard activity could not be loaded.", "error");
    }
  } else if (page === "employer-dashboard") {
    try {
      const [profile, jobs] = await Promise.all([api.getEmployerProfile(), api.listEmployerJobs()]);
      const employerName = document.querySelector("[data-employer-name]");
      if (employerName) employerName.textContent = profile.displayName;
      const activeJobs = jobs.filter((job) => job.status === "ACTIVE");
      const applicationLists = await Promise.all(
        jobs.map((job) => api.listApplicants(job.id).catch(() => [])),
      );
      const allApplicants = applicationLists.flat();
      setDashboardStat("activeJobs", activeJobs.length);
      setDashboardStat("newApplicants", allApplicants.filter((item) => item.status === "PENDING").length);
      setDashboardStat("shortlisted", allApplicants.filter((item) => item.status === "SHORTLISTED").length);
      const profileStatus = document.querySelector("[data-dashboard-profile-status]");
      if (profileStatus) profileStatus.textContent = `${profile.completionPercentage}%`;
    } catch (error) {
      showToast(error.message || "Your hiring activity could not be loaded.", "error");
    }
  }
}

async function filterReportsBySelection() {
  const reports = await api.listReports();
  const filter = document.querySelector("#report-status")?.value ?? "open";
  return filter === "all" ? reports
    : reports.filter((report) => filter === "closed"
      ? ["RESOLVED", "DISMISSED"].includes(canonicalReportStatus(report.status))
      : ["OPEN", "IN_REVIEW"].includes(canonicalReportStatus(report.status)));
}

async function renderEmployerJobs() {
  const statusFilter = document.querySelector("#job-status-filter")?.value ?? "All jobs";
  const filter = statusFilter === "All jobs" ? "" : statusFilter.toUpperCase();
  await renderTableRows(
    "[data-employer-jobs]",
    async () => {
      const rows = await api.listEmployerJobs(filter ? { status: filter } : {});
      return filter ? rows.filter((job) => String(job.status).toUpperCase() === filter) : rows;
    },
    renderEmployerJob,
    "No jobs in this status yet.",
  );
}

async function populateApplicantJobs(select, selectedId) {
  select.innerHTML = `<option value="">Loading your jobs…</option>`;
  try {
    const jobs = await api.listEmployerJobs();
    const eligible = jobs.filter((job) => !["DRAFT", "ARCHIVED"].includes(String(job.status).toUpperCase()));
    if (!eligible.length) {
      select.innerHTML = `<option value="">No jobs with applicant lists</option>`;
      renderTableRows("[data-applicant-rows]", async () => [], renderApplicant, "Create and publish a job to receive applicants.");
      return;
    }
    select.innerHTML = eligible.map((job) => `<option value="${escapeHtml(job.id)}">${escapeHtml(job.title)} · ${escapeHtml(job.status)}</option>`).join("");
    const current = eligible.some((job) => job.id === selectedId) ? selectedId : eligible[0].id;
    select.value = current;
    sessionStorage.setItem("saathi:employer-job-id", current);
     await renderApplicantsForJob(current);
  } catch (error) {
    select.innerHTML = `<option value="">Jobs could not be loaded</option>`;
    renderTableRows("[data-applicant-rows]", async () => { throw error; }, renderApplicant);
  }
}

async function renderApplicantsForJob(jobId) {
  const selectedStatus = document.querySelector("#applicant-status")?.value ?? "ALL";
  if (!jobId) {
    await renderTableRows("[data-applicant-rows]", async () => [], renderApplicant, "Select a job to view applicants.");
    return;
  }
  await renderTableRows(
    "[data-applicant-rows]",
    async () => {
      const rows = await api.listApplicants(jobId);
      return selectedStatus === "ALL"
        ? rows
        : rows.filter((person) => String(person.status).toUpperCase() === selectedStatus);
    },
    renderApplicant,
    "No applicants match this status.",
  );
}

function bindStatusActions() {
  document.addEventListener("click", async (event) => {
    const userView = event.target.closest("[data-admin-view]");
    if (userView) {
      try { await showAdminUser(userView.closest("tr")); }
      catch (error) { showToast(error.message || "Account details could not be loaded.", "error"); }
      return;
    }
    const reportUser = event.target.closest("[data-report-user]");
    if (reportUser) {
      try {
        await showAdminUser({ dataset: { resourceId: reportUser.dataset.reportUser } });
      } catch (error) {
        showToast(error.message || "Reported account details could not be loaded.", "error");
      }
      return;
    }
    const userHistory = event.target.closest("[data-admin-history]");
    if (userHistory) {
      try { await showAdminHistory(userHistory.closest("tr")); }
      catch (error) { showToast(error.message || "Account history could not be loaded.", "error"); }
      return;
    }
    const verificationHistory = event.target.closest("[data-verification-history]");
    if (verificationHistory) {
      try { await showVerificationHistory(verificationHistory.closest("tr")); }
      catch (error) { showToast(error.message || "Verification history could not be loaded.", "error"); }
      return;
    }
    const jobHistory = event.target.closest("[data-job-history]");
    if (jobHistory) {
      try { await showJobModerationHistory(jobHistory.closest("tr")); }
      catch (error) { showToast(error.message || "Moderation history could not be loaded.", "error"); }
      return;
    }
    const previewButton = event.target.closest("[data-preview-job]");
    if (previewButton) {
      showJobPreview(previewButton.closest("form"));
      return;
    }
    const evidenceButton = event.target.closest("[data-review-evidence]");
    if (evidenceButton) {
      const row = evidenceButton.closest("tr");
      const popup = window.open("about:blank", "_blank");
      const requestId = row?.dataset.resourceId;
      try {
        const reason = await askForReason("Reason for opening private verification evidence");
        if (!reason) {
          popup?.close();
          return;
        }
        const evidence = await api.listVerificationEvidence(requestId);
        if (!evidence.length) {
          popup?.close();
          showToast("No evidence has been uploaded for this request.", "error");
          return;
        }
        const selected = evidence.length === 1 ? evidence[0] : await chooseEvidence(evidence);
        if (!selected) {
          popup?.close();
          return;
        }
        const access = await api.createEvidenceAccessLink(selected.id, reason);
        if (!access.accessPath?.startsWith("/api/v1/private-files/")) {
          popup?.close();
          throw new Error("The private access link was invalid.");
        }
        if (popup) popup.location = `${window.location.origin}${access.accessPath}`;
        else window.location.assign(access.accessPath);
      } catch (error) {
        popup?.close();
        showToast(error.message || "Evidence could not be opened.", "error");
      }
      return;
    }
    const button = event.target.closest("[data-status-action]");
    if (!button) return;
    const next = button.dataset.statusAction;
    const row = button.closest("tr");
    const type = row?.dataset.resourceType;
    const id = row?.dataset.resourceId;
    if (type && id) {
      let reason = "";
      if (document.body.dataset.role === "admin") {
        reason = await askForReason(`Record a reason for: ${next}`);
        if (reason === null) return;
      }
      try {
        button.disabled = true;
        await api.updateAdminStatus(type, id, next, {
          jobId: row.dataset.jobId,
          reason,
          suspendEmployer: next === "RemovedAndSuspended",
        });
      } catch (error) {
        showToast(error.message || "This action could not be completed.", "error");
        button.disabled = false;
        return;
      }
    }
    const status = row?.querySelector(".status-badge");
    if (status) {
      status.textContent = next;
      status.className = `status-badge ${next === "Approved" || next === "Accepted" ? "status-badge--success" : next === "Rejected" || next === "Removed" || next === "Suspended" ? "status-badge--danger" : "status-badge--pending"}`;
    }
    if (type === "user") {
      const nextAction = next === "Suspended" ? "Active" : "Suspended";
      button.dataset.statusAction = nextAction;
      button.textContent = nextAction === "Active" ? "Reinstate" : "Suspend";
      button.disabled = false;
    } else if (type && id) {
      button.disabled = false;
    }
    showToast(`${type === "verification" ? "Verification request" : type === "job" ? "Job moderation" : type === "report" ? "Report" : "Account"} updated.`, "success");
    if (type === "verification") renderTableRows("[data-verification-rows]", () => api.listVerificationRequests(
      document.querySelector("#verification-role")?.value ?? "",
    ), renderVerification);
    if (type === "job") renderTableRows("[data-moderation-jobs]", () => api.listModerationJobs(), renderModerationJob);
    if (type === "report") renderTableRows("[data-report-rows]", filterReportsBySelection, renderReport);
  });
}

function chooseEvidence(files) {
  return new Promise((resolve) => {
    const dialog = document.createElement("dialog");
    dialog.className = "reason-dialog";
    dialog.innerHTML = `<section class="form-card"><h2>Select a private evidence file</h2><p class="muted small">Opening creates a single-use link that expires shortly.</p><div data-evidence-options></div><button class="btn btn-secondary" type="button" data-cancel-evidence>Cancel</button></section>`;
    const options = dialog.querySelector("[data-evidence-options]");
    files.forEach((file, index) => {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "btn btn-secondary btn-block mb-10";
      button.textContent = `${file.contentType} · ${Math.ceil(file.fileSize / 1024)} KB · uploaded ${new Date(file.createdAt ?? file.uploadedAt).toLocaleString()}`;
      button.addEventListener("click", () => {
        resolve(file);
        dialog.close();
      });
      options.append(button);
    });
    dialog.querySelector("[data-cancel-evidence]").addEventListener("click", () => {
      resolve(null);
      dialog.close();
    });
    dialog.addEventListener("cancel", () => resolve(null), { once: true });
    dialog.addEventListener("close", () => dialog.remove(), { once: true });
    document.body.append(dialog);
    dialog.showModal();
  });
}

function showJobPreview(form) {
  if (!form?.reportValidity()) return;
  const fields = Object.fromEntries(new FormData(form).entries());
  const dialog = document.createElement("dialog");
  dialog.className = "preview-dialog";
  dialog.innerHTML = `
    <div class="card">
      <button class="icon-btn preview-close" type="button" aria-label="Close preview">×</button>
      <span class="eyebrow">${escapeHtml(fields.category)} opportunity</span>
      <h2>${escapeHtml(fields.title)}</h2>
      <p class="muted">${escapeHtml(fields.locality)}, ${escapeHtml(fields.city)} · ${escapeHtml(fields.postalCode)}</p>
      <p>${escapeHtml(fields.description)}</p>
      <p><strong>Daily duties:</strong><br>${escapeHtml(fields.dailyDuties).replaceAll("\n", "<br>")}</p>
      <p class="salary">₹${escapeHtml(fields.salaryMin)}–₹${escapeHtml(fields.salaryMax)} · ${escapeHtml(fields.paymentFrequency)}</p>
      <p class="small muted">Public preview shows coarse location only. Your exact home address is not included.</p>
    </div>`;
  document.body.append(dialog);
  dialog.querySelector(".preview-close").addEventListener("click", () => dialog.close());
  dialog.addEventListener("click", (event) => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener("close", () => dialog.remove(), { once: true });
  dialog.showModal();
  dialog.querySelector(".preview-close").focus();
}

function askForReason(title) {
  return new Promise((resolve) => {
    const dialog = document.createElement("dialog");
    dialog.className = "reason-dialog";
    dialog.innerHTML = `
      <form method="dialog" class="form-card" data-reason-form>
        <h2>${escapeHtml(title)}</h2>
        <p class="muted small">A reason is required for this administrative action.</p>
        <div class="field"><label for="action-reason">Reason</label><textarea id="action-reason" name="reason" minlength="5" maxlength="500" required></textarea><span class="field-error" aria-live="polite"></span></div>
        <div class="form-actions"><button class="btn btn-secondary" value="cancel">Cancel</button><button class="btn btn-primary" value="confirm">Continue</button></div>
      </form>`;
    document.body.append(dialog);
    const form = dialog.querySelector("form");
    form.addEventListener("submit", (event) => {
      if (event.submitter?.value === "cancel") {
        resolve(null);
        return;
      }
      const field = form.elements.reason;
      if (!field.checkValidity() || field.value.trim().length < 5) {
        event.preventDefault();
        field.setCustomValidity(field.value.trim().length < 5 ? "Enter at least 5 non-space characters." : "");
        field.reportValidity();
        field.addEventListener("input", () => field.setCustomValidity(""), { once: true });
        return;
      }
      resolve(field.value.trim());
    });
    dialog.addEventListener("close", () => {
      if (!dialog.returnValue || dialog.returnValue === "cancel") resolve(null);
      dialog.remove();
    }, { once: true });
    dialog.showModal();
    dialog.querySelector("textarea").focus();
  });
}

function readSidebarFilters() {
  const panel = document.querySelector(".filter-panel");
  if (!panel) return {};
  const selectedCategories = [...panel.querySelectorAll('[name="categoryFilter"]:checked')].map((input) => input.value);
  const minSalary = panel.querySelector('[name="salaryMin"]')?.value ?? "";
  const maxSalary = panel.querySelector('[name="salaryMax"]')?.value ?? "";
  const paymentFrequency = panel.querySelector('[name="paymentFrequency"]')?.value ?? "";
  const minDailyHours = panel.querySelector('[name="minDailyHours"]')?.value ?? "";
  const maxDailyHours = panel.querySelector('[name="maxDailyHours"]')?.value ?? "";
  const accommodation = panel.querySelector('[name="accommodation"]:checked')?.value ?? "";
  const food = panel.querySelector('[name="food"]:checked')?.value ?? "";
  return {
    ...(selectedCategories.length ? { category: selectedCategories } : {}),
    ...(minSalary ? { salaryMin: minSalary } : {}),
    ...(maxSalary ? { salaryMax: maxSalary } : {}),
    ...(paymentFrequency ? { paymentFrequency } : {}),
    ...(minDailyHours ? { minDailyHours } : {}),
    ...(maxDailyHours ? { maxDailyHours } : {}),
    ...(accommodation ? { accommodation } : {}),
    ...(food ? { food } : {}),
  };
}

function initSearch() {
  window.addEventListener("saathi:report-submitted", () => {
    renderTableRows("[data-my-reports]", () => api.listMyReports(), renderMyReport, "No reports submitted yet.");
  });
  window.addEventListener("saathi:job-search", (event) => {
    searchFilters = event.detail;
    activeFilters = { ...searchFilters, ...readSidebarFilters(), page: 0 };
    renderJobs(activeFilters);
  });
  window.addEventListener("saathi:admin-user-search", (event) => {
    renderTableRows("[data-admin-users]", () => api.listAdminUsers(event.detail), renderAdminUser, "No accounts match those filters.");
  });
  document.querySelector("#report-status")?.addEventListener("change", () => {
    renderTableRows("[data-report-rows]", filterReportsBySelection, renderReport);
  });
  document.querySelector("#verification-role")?.addEventListener("change", (event) => {
    renderTableRows("[data-verification-rows]", () => api.listVerificationRequests(event.target.value), renderVerification);
  });
  document.querySelector("#moderation-filter")?.addEventListener("change", (event) => {
    const filter = event.target.value.toLowerCase().replaceAll(" ", "-");
    const queue = filter === "all-listings" ? "all" : filter;
    renderTableRows("[data-moderation-jobs]", () => api.listModerationJobs(queue), renderModerationJob);
  });
  const applicantJob = document.querySelector("#applicant-job");
  if (applicantJob) {
    applicantJob.addEventListener("change", () => {
      sessionStorage.setItem("saathi:employer-job-id", applicantJob.value);
      renderApplicantsForJob(applicantJob.value);
    });
  }
  document.querySelector("#job-status-filter")?.addEventListener("change", renderEmployerJobs);
  const applicantStatus = document.querySelector("#applicant-status");
  applicantStatus?.addEventListener("change", () => renderApplicantsForJob(applicantJob?.value));
  document.querySelector("#application-filter")?.addEventListener("change", renderApplications);
  document.querySelectorAll(".filter-panel input, .filter-panel select").forEach((input) => {
    input.addEventListener("change", () => {
      activeFilters = { ...searchFilters, ...readSidebarFilters() };
      activeFilters.page = 0;
      renderJobs(activeFilters);
    });
  });
  document.querySelectorAll("[data-clear-filters]").forEach((button) => {
    button.addEventListener("click", () => {
      document.querySelectorAll(".filter-panel input").forEach((input) => {
        if (input.type === "checkbox") input.checked = false;
        else input.value = "";
      });
      document.querySelectorAll(".filter-panel select").forEach((select) => { select.value = ""; });
      document.querySelectorAll('[data-form="job-search"]').forEach((form) => form.reset());
      searchFilters = {};
      activeFilters = { page: 0, sort: "NEWEST" };
      renderJobs(activeFilters);
    });
  });
  document.querySelectorAll("#sort-jobs, #worker-sort").forEach((select) => {
    select.addEventListener("change", () => {
      activeFilters = { ...activeFilters, sort: select.value };
      activeFilters.page = 0;
      renderJobs(activeFilters);
    });
  });
  document.querySelector("[data-job-pagination]")?.addEventListener("click", (event) => {
    const button = event.target.closest("[data-job-page]");
    if (!button || button.disabled) return;
    activeFilters = { ...activeFilters, page: Number(button.dataset.jobPage) };
    renderJobs(activeFilters);
  });
  document.addEventListener("click", (event) => {
    const editLink = event.target.closest("[data-edit-job]");
    if (editLink) sessionStorage.setItem("saathi:edit-job-id", editLink.dataset.editJob);
    const applicantLink = event.target.closest("[data-applicant-job]");
    if (applicantLink) sessionStorage.setItem("saathi:employer-job-id", applicantLink.dataset.applicantJob);
  });
  document.addEventListener("click", async (event) => {
    const statusButton = event.target.closest("[data-job-status]");
    const archiveButton = event.target.closest("[data-job-archive]");
    const row = event.target.closest('tr[data-resource-type="job-posting"]');
    if (!row || (!statusButton && !archiveButton)) return;
    try {
      if (archiveButton) {
        await api.archiveJob(row.dataset.resourceId);
        showToast("Job archived.", "success");
      } else {
        const status = statusButton.dataset.jobStatus;
        if (status === "ACTIVE") await api.publishJob(row.dataset.resourceId);
        else await api.changeJobStatus(row.dataset.resourceId, status);
        showToast(`Job ${status === "ACTIVE" ? "published or reopened" : status.toLowerCase()}.`, "success");
      }
      renderEmployerJobs();
    } catch (error) {
      showToast(error.message || "The job status could not be changed.", "error");
    }
  });
}

async function initJobForm() {
  const form = document.querySelector('[data-form="edit-job"]');
  if (!form) return;
  form.inert = true;
  const jobId = sessionStorage.getItem("saathi:edit-job-id");
  if (!jobId) {
    showToast("Choose a job from Manage jobs before editing.", "error");
    return;
  }
  try {
    const job = await api.getEmployerJob(jobId);
    const fields = {
      title: job.title,
      category: job.category,
      description: job.description,
      dailyDuties: job.dailyDuties,
      city: job.city,
      state: job.state,
      locality: job.locality,
      postalCode: job.postalCode,
      salaryMin: job.salaryMin,
      salaryMax: job.salaryMax,
      paymentFrequency: job.paymentFrequency,
      workStartTime: job.workStartTime,
      workEndTime: job.workEndTime,
      workingDaysPerWeek: job.workingDaysPerWeek,
      weeklyRestDays: job.weeklyRestDays,
      vacancies: job.vacancies,
      experienceRequirements: job.experienceRequirements,
      preferredJoiningDate: job.preferredJoiningDate,
    };
    for (const [name, value] of Object.entries(fields)) {
      const input = form.elements.namedItem(name);
      if (input && value != null) {
        input.value = name === "workStartTime" || name === "workEndTime"
          ? String(value).slice(0, 5)
          : value;
      }
    }
    form.elements.namedItem("foodProvided").checked = Boolean(job.foodProvided);
    form.elements.namedItem("accommodationProvided").checked = Boolean(job.accommodationProvided);
    form.inert = false;
    const status = document.querySelector("[data-edit-job-status]");
    if (status) {
      status.textContent = job.status;
      status.className = `status-badge ${job.status === "ACTIVE" ? "status-badge--success" : "status-badge--neutral"}`;
    }
  } catch (error) {
    showToast(error.message || "Job details could not be loaded.", "error");
  }
}

export async function initPage() {
  const page = document.body.dataset.page;
  const reportJobId = new URLSearchParams(window.location.search).get("jobId");
  const reportJobField = document.querySelector('[data-form="report-submit"] [name="jobId"]');
  if (reportJobId && reportJobField) {
    reportJobField.value = reportJobId;
    const categoryField = document.querySelector('[data-form="report-submit"] [name="category"]');
    if (categoryField) categoryField.value = "SUSPICIOUS_JOB";
  }
  document.documentElement.dataset.dataMode = "api";
  bindJobActions();
  bindStatusActions();
  bindJobLinks();
  renderDataTables();
  initSearch();
  initJobForm();
  if (["jobs", "worker-browse-jobs", "worker-dashboard"].includes(page)) {
    await renderJobs();
  } else if (page === "saved-jobs") {
    await renderSavedJobs();
  } else if (page === "job-details") {
    await renderJobDetails();
  } else if (page === "worker-applications") {
    await renderApplications();
  }
}
