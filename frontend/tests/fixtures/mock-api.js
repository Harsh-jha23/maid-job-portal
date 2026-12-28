// Test-only adapter. Production pages never import this module.
import {
  adminUsers,
  adminStatistics,
  applicants,
  applications,
  employerProfile,
  employerJobs,
  jobs,
  reports,
  verificationRequests,
  workerProfile,
} from "./mock-data.js";

const savedJobIds = new Set();
const savedStateKey = "saathi:preview-saved-job-ids";
const appliedStateKey = "saathi:preview-applied-job-ids";

function readSessionIds(key, fallback) {
  try {
    const stored = sessionStorage.getItem(key);
    return new Set(stored ? JSON.parse(stored) : fallback);
  } catch {
    return new Set(fallback);
  }
}

function writeSessionIds(key, values) {
  try {
    sessionStorage.setItem(key, JSON.stringify([...values]));
  } catch {
    // The preview remains usable if browser storage is disabled.
  }
}

for (const id of readSessionIds(savedStateKey, ["job-103"])) savedJobIds.add(id);
const appliedJobIds = readSessionIds(appliedStateKey, []);
const delay = (value) => new Promise((resolve) => window.setTimeout(() => resolve(structuredClone(value)), 180));

function matchesJob(job, filters = {}) {
  const search = String(filters.search ?? "").trim().toLowerCase();
  const city = String(filters.city ?? "").trim().toLowerCase();
  const category = String(filters.category ?? "").trim().toLowerCase();
  const categories = Array.isArray(filters.category) ? filters.category.map((value) => String(value).toLowerCase()) : [];
  const accommodation = filters.accommodation === true || filters.accommodation === "true";
  const food = filters.food === true || filters.food === "true";
  const salaryMin = Number(filters.salaryMin || 0);
  const hours = String(filters.hours ?? "").trim().toLowerCase();

  return (!search || `${job.title} ${job.city} ${job.locality} ${job.postalCode} ${job.category}`.toLowerCase().includes(search))
    && (!city || `${job.city} ${job.locality} ${job.postalCode}`.toLowerCase().includes(city))
    && ((!category && categories.length === 0) || job.category.toLowerCase() === category || categories.includes(job.category.toLowerCase()))
    && (!accommodation || job.accommodation)
    && (!food || job.food)
    && (!salaryMin || job.salaryMax >= salaryMin)
    && (!hours || `${job.hours} ${job.schedule}`.toLowerCase().includes(hours));
}

export async function listJobs(filters = {}) {
  const results = jobs.filter((job) => matchesJob(job, filters));
  return delay(results);
}

export async function getJob(id) {
  return delay(jobs.find((job) => job.id === id) ?? null);
}

export async function listSavedJobs() {
  for (const id of savedJobIds) {
    if (!jobs.some((job) => job.id === id)) savedJobIds.delete(id);
  }
  return delay(jobs.filter((job) => savedJobIds.has(job.id)));
}

export async function saveJob(id) {
  savedJobIds.add(id);
  writeSessionIds(savedStateKey, savedJobIds);
  return delay({ saved: true, jobId: id });
}

export async function unsaveJob(id) {
  savedJobIds.delete(id);
  writeSessionIds(savedStateKey, savedJobIds);
  return delay({ saved: false, jobId: id });
}

export async function applyToJob(id) {
  const job = jobs.find((entry) => entry.id === id);
  if (appliedJobIds.has(id) || applications.some((entry) => entry.jobId === id)) {
    return delay({ conflict: true, jobId: id });
  }
  appliedJobIds.add(id);
  writeSessionIds(appliedStateKey, appliedJobIds);
  const application = {
    id: `demo-${Date.now()}`,
    jobId: id,
    title: job?.title ?? "Household opportunity",
    employer: job?.employer ?? "Saathi employer",
    date: new Intl.DateTimeFormat("en-IN", { dateStyle: "medium" }).format(new Date()),
    status: "PENDING",
  };
  applications.unshift(application);
  return delay(application);
}

export async function listApplications() {
  const previewApplications = [...applications];
  for (const id of appliedJobIds) {
    const job = jobs.find((entry) => entry.id === id);
    if (job && !previewApplications.some((entry) => entry.jobId === id)) {
      previewApplications.unshift({
        id: `preview-${id}`,
        jobId: job.id,
        title: job.title,
        employer: job.employer,
        date: "Just now",
        status: "PENDING",
      });
    }
  }
  return delay(previewApplications);
}

export async function getApplication(id) {
  const application = applications.find((entry) => entry.id === id);
  if (!application) return delay(null);
  const job = jobs.find((entry) => entry.id === application.jobId);
  return delay({
    ...application,
    status: application.status === "Submitted" ? "PENDING" : application.status.toUpperCase(),
    appliedAt: application.appliedAt ?? new Date().toISOString(),
    statusChangedAt: application.statusChangedAt ?? new Date().toISOString(),
    updatedAt: application.updatedAt ?? new Date().toISOString(),
    job: job ?? {},
    history: [{ status: application.status === "Submitted" ? "PENDING" : application.status.toUpperCase(), actorRole: "WORKER", changedAt: application.appliedAt ?? new Date().toISOString(), note: "Application submitted" }],
  });
}

export async function withdrawApplication(id) {
  const application = applications.find((entry) => entry.id === id);
  if (application) application.status = "WITHDRAWN";
  return delay(application ?? { id, status: "WITHDRAWN" });
}

export async function getWorkerProfile() {
  return delay(workerProfile);
}

export async function getEmployerProfile() {
  return delay(employerProfile);
}

export async function getEmployerAddress() {
  return delay({});
}

export async function updateWorkerProfile(data) {
  Object.assign(workerProfile, data);
  if (typeof workerProfile.categories === "string") workerProfile.categories = [workerProfile.categories];
  return delay(workerProfile);
}

export async function listEmployerJobs() {
  return delay(employerJobs);
}

export async function createJob(data) {
  const id = `demo-job-${Date.now()}`;
  const job = {
    id,
    title: data.title,
    city: data.city,
    salary: `₹${data.salaryMin}–₹${data.salaryMax}`,
    applicants: 0,
    status: "Draft",
    posted: "Just now",
    category: data.category,
    duties: data.dailyDuties,
  };
  employerJobs.unshift(job);
  return delay(job);
}

export async function updateJob(id, data) {
  const job = employerJobs.find((entry) => entry.id === id);
  if (job) Object.assign(job, {
    title: data.title,
    city: data.city,
    salary: `₹${data.salaryMin}–₹${data.salaryMax}`,
    status: job.status === "Expired" ? "Expired" : "Active",
  });
  return delay({ id, ...data, status: job?.status ?? "Active" });
}

export async function changeJobStatus(id, status) {
  const job = employerJobs.find((entry) => entry.id === id);
  if (job) job.status = status;
  return delay(job ?? { id, status });
}

export async function updateEmployerProfile(data) {
  Object.assign(employerProfile, data);
  return delay({ updated: true, profile: employerProfile });
}

export async function updateEmployerAddress(data) {
  return delay({ updated: true, address: data });
}

export async function login() {
  return delay({ authenticated: true, mode: "demo" });
}

export async function register() {
  return delay({ created: true, mode: "demo" });
}

export async function verifyOtp() {
  return delay({ verified: true, verificationGrant: "demo-grant", mode: "demo" });
}

export async function requestOtp(phone, purpose) {
  return delay({
    challengeId: `demo-challenge-${Date.now()}`,
    phone,
    purpose,
    expiresInSeconds: 300,
  });
}

export async function submitDemoForm() {
  return delay({ submitted: true, mode: "demo" });
}

export async function listApplicants(jobId = "current") {
  const rows = jobId === "current" ? applicants : applicants.filter((person) => person.jobId === jobId);
  return delay(rows.map((person) => ({
    ...person,
    status: person.status === "Submitted" ? "PENDING" : person.status.toUpperCase(),
    appliedAt: person.appliedAt ?? new Date().toISOString(),
  })));
}

export async function getApplicant(jobId, applicationId) {
  const person = applicants.find((entry) => entry.id === applicationId && entry.jobId === jobId);
  if (!person) return delay(null);
  return delay({
    ...person,
    applicationId: person.id,
    workerName: person.name,
    city: "Bengaluru",
    locality: "Jayanagar",
    experienceYears: Number.parseFloat(person.experience) || null,
    experienceSummary: "Experienced household worker.",
    skillsSummary: person.skills,
    skills: String(person.skills ?? "").split(",").map((value) => value.trim()),
    categories: ["Cleaning"],
    languages: ["Kannada", "Hindi"],
    identityVerificationStatus: "NOT_SUBMITTED",
    status: person.status === "Submitted" ? "PENDING" : person.status.toUpperCase(),
    history: [{ status: person.status === "Submitted" ? "PENDING" : person.status.toUpperCase(), actorRole: "SYSTEM", changedAt: new Date().toISOString(), note: "Preview status" }],
  });
}

export async function updateApplicationStatus(jobId, applicationId, status) {
  const person = applicants.find((entry) => entry.id === applicationId && entry.jobId === jobId);
  if (person) person.status = status;
  return delay(person ?? { id: applicationId, jobId, status });
}

export async function listAdminUsers(filters = {}) {
  const search = String(filters.search ?? "").trim().toLowerCase();
  const role = String(filters.role ?? "").trim().toLowerCase();
  const status = String(filters.status ?? "").trim().toLowerCase();
  return delay(adminUsers.filter((user) =>
    (!search || `${user.name} ${user.id} ${user.role}`.toLowerCase().includes(search))
    && (!role || role === "all roles" || user.role.toLowerCase() === role)
    && (!status || status === "all statuses" || user.status.toLowerCase() === status)));
}

export async function listReports() {
  return delay(reports);
}

export async function listVerificationRequests() {
  return delay(verificationRequests);
}

export async function listModerationJobs() {
  return delay(jobs.slice(0, 3).map((job, index) => ({
    ...job,
    reviewStatus: index === 1 ? "Flagged" : "Needs review",
    submitted: index === 0 ? "Today" : "Yesterday",
  })));
}

export async function getAdminStatistics() {
  return delay(adminStatistics);
}

export async function updateDemoStatus(type, id, status) {
  const collections = {
    application: applications,
    applicant: applicants,
    user: adminUsers,
    report: reports,
    verification: verificationRequests,
    job: jobs,
  };
  const item = collections[type]?.find((entry) => entry.id === id);
  if (item) {
    item.status = status;
    if (type === "job") item.reviewStatus = status;
  }
  return delay({ updated: true, id, status });
}
