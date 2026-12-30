import { api } from "./api.js";
import { showToast, setButtonBusy } from "./ui.js";

const pendingRegistrations = new WeakMap();
let otpChallengeId = null;
let recoveryChallengeId = null;

function validateAge(input) {
  if (!input.value) return true;
  const birthDate = new Date(`${input.value}T00:00:00`);
  if (Number.isNaN(birthDate.getTime())) return false;
  const today = new Date();
  let age = today.getFullYear() - birthDate.getFullYear();
  const beforeBirthday = today.getMonth() < birthDate.getMonth()
    || (today.getMonth() === birthDate.getMonth() && today.getDate() < birthDate.getDate());
  if (beforeBirthday) age -= 1;
  return age >= 18;
}

function setFieldError(input, message) {
  input.setAttribute("aria-invalid", "true");
  const field = input.closest(".field");
  const error = field?.querySelector(".field-error");
  if (error) error.textContent = message;
}

function clearFieldError(input) {
  input.removeAttribute("aria-invalid");
  const field = input.closest(".field");
  const error = field?.querySelector(".field-error");
  if (error) error.textContent = "";
}

function validateForm(form) {
  let valid = form.reportValidity();
  for (const input of form.querySelectorAll("input, select, textarea")) {
    clearFieldError(input);
    if (!input.checkValidity()) {
      setFieldError(input, input.validationMessage || "Please check this field.");
      valid = false;
    }
    if (input.name === "dateOfBirth" && input.value && !validateAge(input)) {
      setFieldError(input, "Workers must be at least 18 years old to register.");
      valid = false;
    }
    if (input.name === "confirmPassword") {
      const password = form.querySelector('[name="password"]');
      if (password && input.value !== password.value) {
        setFieldError(input, "Passwords do not match.");
        valid = false;
      }
    }
  }
  const salaryMin = form.elements.namedItem("salaryMin") ?? form.elements.namedItem("preferredSalaryMin");
  const salaryMax = form.elements.namedItem("salaryMax") ?? form.elements.namedItem("preferredSalaryMax");
  if (salaryMin?.value && salaryMax?.value && Number(salaryMax.value) < Number(salaryMin.value)) {
    setFieldError(salaryMax, "Maximum pay must be at least the minimum pay.");
    valid = false;
  }
  if (!valid) form.querySelector('[aria-invalid="true"]')?.focus();
  return valid;
}

function formDataObject(form) {
  const result = {};
  for (const [key, value] of new FormData(form).entries()) {
    if (Object.hasOwn(result, key)) {
      result[key] = Array.isArray(result[key]) ? [...result[key], value] : [result[key], value];
    } else {
      result[key] = value;
    }
  }
  form.querySelectorAll('input[type="checkbox"][name]').forEach((input) => {
    result[input.name] = input.checked;
  });
  return result;
}

function stringList(value) {
  if (Array.isArray(value)) return value.map((item) => String(item).trim()).filter(Boolean);
  if (typeof value === "string" && value.trim()) return [value.trim()];
  return [];
}

function optionalNumber(value) {
  if (value === undefined || value === null || String(value).trim() === "") return null;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

function jobPostingPayload(fields) {
  return {
    title: fields.title?.trim(),
    category: fields.category?.trim(),
    description: fields.description?.trim(),
    dailyDuties: fields.dailyDuties?.trim(),
    city: fields.city?.trim(),
    state: fields.state?.trim(),
    locality: fields.locality?.trim(),
    postalCode: fields.postalCode?.trim(),
    salaryMin: optionalNumber(fields.salaryMin),
    salaryMax: optionalNumber(fields.salaryMax),
    paymentFrequency: String(fields.paymentFrequency ?? "").toUpperCase(),
    workStartTime: fields.workStartTime,
    workEndTime: fields.workEndTime,
    workingDaysPerWeek: Number(fields.workingDaysPerWeek),
    weeklyRestDays: fields.weeklyRestDays?.trim(),
    foodProvided: Boolean(fields.foodProvided),
    accommodationProvided: Boolean(fields.accommodationProvided),
    vacancies: Number(fields.vacancies),
    experienceRequirements: fields.experienceRequirements?.trim(),
    preferredJoiningDate: fields.preferredJoiningDate,
  };
}

function workerProfilePayload(fields) {
  const preferredLocations = String(fields.preferredLocationsText ?? "")
    .split(",")
    .map((city) => city.trim())
    .filter(Boolean)
    .map((city) => ({ city, locality: null, state: null, postalCode: null }));
  return {
    fullName: fields.fullName,
    dateOfBirth: fields.dateOfBirth,
    gender: fields.gender || null,
    city: fields.city,
    locality: fields.locality,
    state: fields.state,
    postalCode: fields.postalCode,
    preferredSalaryMin: optionalNumber(fields.preferredSalaryMin),
    preferredSalaryMax: optionalNumber(fields.preferredSalaryMax),
    expectedSalary: optionalNumber(fields.expectedSalary),
    paymentFrequency: fields.paymentFrequency || null,
    experienceYears: optionalNumber(fields.experienceYears),
    experienceSummary: fields.experienceSummary || null,
    skillsSummary: fields.skillsSummary || null,
    workingHours: fields.workingHours || null,
    availability: fields.availability || null,
    visibility: fields.visibility || "PRIVATE",
    workCategories: stringList(fields.workCategories),
    skills: stringList(fields.skills),
    languages: stringList(fields.languages),
    preferredLocations,
  };
}

function employerProfilePayload(fields) {
  return {
    displayName: fields.displayName,
    email: fields.email || null,
    description: fields.description || null,
    residentialAddress: fields.residentialAddress || null,
    city: fields.city,
    locality: fields.locality,
    state: fields.state,
    postalCode: fields.postalCode,
    propertyType: fields.propertyType || null,
    visibility: fields.visibility || "PRIVATE",
  };
}

async function startRegistration(form) {
  if (!validateForm(form)) return;
  const role = form.dataset.form.startsWith("worker") ? "worker" : "employer";
  const fields = formDataObject(form);
  delete fields.consent;
  delete fields.confirmPassword;
  const button = form.querySelector('[type="submit"]');
  if (button) setButtonBusy(button, true, "Sending code…");
  try {
    const challenge = await api.requestOtp(fields.phone, `${role}_registration`);
    pendingRegistrations.set(form, { role, fields, challengeId: challenge.challengeId });
    form.querySelector("[data-registration-fields]").hidden = true;
    const otpStep = form.querySelector("[data-otp-inline]");
    otpStep.hidden = false;
    const code = otpStep.querySelector('input[name="otpCode"]');
    code.disabled = false;
    code.focus();
    const devCode = otpStep.querySelector("[data-development-code]");
    if (devCode) {
      devCode.textContent = challenge.developmentCode
        ? `Development code: ${challenge.developmentCode}`
        : "";
    }
    showToast("Code sent. Enter the code to finish creating your account.", "success");
  } catch (error) {
    showToast(error.message || "We could not send a code. Please try again.", "error");
  } finally {
    if (button?.isConnected) setButtonBusy(button, false);
  }
}

async function finishRegistration(form, button) {
  const pending = pendingRegistrations.get(form);
  const otp = form.querySelector('[name="otpCode"]');
  clearFieldError(otp);
  if (!otp.checkValidity()) {
    setFieldError(otp, otp.validationMessage || "Enter the 6-digit code.");
    otp.focus();
    return;
  }
  setButtonBusy(button, true, "Verifying…");
  try {
    const verification = await api.verifyOtp(pending.challengeId, otp.value);
    const fields = { ...pending.fields, phoneVerificationGrant: verification.verificationGrant };
    const registrationPayload = { ...fields, phoneNumber: fields.phone };
    if (pending.role === "employer") {
      registrationPayload.displayName = fields.fullName;
      delete registrationPayload.fullName;
    }
    delete registrationPayload.phone;
    delete registrationPayload.confirmPassword;
    await api.register(pending.role, registrationPayload);
    pending.fields.password = "";
    pendingRegistrations.delete(form);
    form.reset();
    showToast(
      "Phone verified and account created. You can sign in now.",
      "success",
    );
    window.setTimeout(() => {
      window.location.href = pending.role === "worker" ? "/worker-login.html" : "/employer-login.html";
    }, 650);
  } catch (error) {
    showToast(error.message || "We could not verify the code. Please try again.", "error");
  } finally {
    if (button?.isConnected) setButtonBusy(button, false);
  }
}

async function createDemoAccount(form) {
  const fields = formDataObject(form);
  const role = form.dataset.role;
  const password = fields.password;
  const button = form.querySelector('[type="submit"]');
  setButtonBusy(button, true, "Creating account…");

  let account;
  try {
    account = await api.createDemoAccount(role, password);
  } catch (error) {
    showToast(error.message || "The demo account could not be created.", "error");
    setButtonBusy(button, false);
    return;
  }

  let signedIn = false;
  try {
    await api.login(account.loginId, password, role);
    signedIn = true;
  } catch {
    // Keep the generated login ID available even if automatic sign-in is unavailable.
  }

  const result = form.parentElement.querySelector("[data-demo-account-result]");
  const dashboardPath = role === "worker" ? "/worker-dashboard.html" : "/employer-dashboard.html";
  const loginPath = role === "worker" ? "/worker-login.html" : "/employer-login.html";
  if (result) {
    result.querySelector("[data-demo-account-name]").textContent = account.displayName;
    result.querySelector("[data-demo-account-login-id]").textContent = account.loginId;
    const continueLink = result.querySelector("[data-demo-account-continue]");
    continueLink.href = signedIn ? dashboardPath : loginPath;
    continueLink.textContent = signedIn ? "Continue to dashboard" : "Go to sign in";
    form.reset();
    form.hidden = true;
    result.hidden = false;
    result.focus();
  }
  showToast(
    signedIn ? "Demo account created and signed in." : "Demo account created. Save its login ID.",
    "success",
  );
  setButtonBusy(button, false);
}

async function requestStandaloneOtp(button) {
  const form = button.closest("form");
  const phone = form.querySelector('[name="phone"]');
  clearFieldError(phone);
  if (!phone.checkValidity()) {
    setFieldError(phone, phone.validationMessage || "Enter a valid phone number.");
    phone.focus();
    return;
  }
  setButtonBusy(button, true, "Sending code…");
  try {
    const result = await api.requestOtp(phone.value, "password_recovery");
    otpChallengeId = result.challengeId;
    showToast(
      result.developmentCode
        ? `Development code: ${result.developmentCode}`
        : "If the number is eligible, a code has been sent.",
      "success",
    );
    form.querySelector('[name="code"]')?.focus();
  } catch (error) {
    showToast(error.message || "We could not send a code.", "error");
  } finally {
    setButtonBusy(button, false);
  }
}

async function requestRecoveryCode(button) {
  const form = button.closest("form");
  const phone = form.querySelector('[name="phone"]');
  clearFieldError(phone);
  if (!phone.checkValidity()) {
    setFieldError(phone, phone.validationMessage || "Enter a valid phone number.");
    phone.focus();
    return;
  }
  setButtonBusy(button, true, "Sending code…");
  try {
    const challenge = await api.requestOtp(phone.value, "password_recovery");
    recoveryChallengeId = challenge.challengeId;
    const verification = form.querySelector("[data-recovery-verification]");
    verification.hidden = false;
    verification.querySelectorAll("input").forEach((input) => { input.disabled = false; });
    const devCode = verification.querySelector("[data-development-code]");
    if (devCode) {
      devCode.textContent = challenge.developmentCode
        ? `Development code: ${challenge.developmentCode}`
        : "";
    }
    verification.querySelector('[name="code"]')?.focus();
    showToast(
      challenge.developmentCode
        ? `Development code: ${challenge.developmentCode}`
        : "If the number is eligible, a code has been sent.",
      "success",
    );
  } catch (error) {
    showToast(error.message || "We could not send a code. Please try again.", "error");
  } finally {
    setButtonBusy(button, false);
  }
}

async function finishPasswordRecovery(form, button) {
  if (!recoveryChallengeId) {
    showToast("Request a verification code first.", "error");
    return;
  }
  if (!validateForm(form)) return;
  const fields = formDataObject(form);
  if (fields.newPassword !== fields.confirmPassword) {
    const confirm = form.querySelector('[name="confirmPassword"]');
    setFieldError(confirm, "Passwords do not match.");
    confirm.focus();
    return;
  }
  setButtonBusy(button, true, "Verifying…");
  try {
    const verification = await api.verifyOtp(recoveryChallengeId, fields.code);
    await api.recoverPassword(verification.verificationGrant, fields.newPassword);
    recoveryChallengeId = null;
    form.reset();
    form.querySelector("[data-recovery-verification]").hidden = true;
    showToast("Password updated. Sign in with your new password.", "success");
  } catch (error) {
    showToast(error.message || "We could not update your password.", "error");
  } finally {
    if (button?.isConnected) setButtonBusy(button, false);
  }
}

async function handleSubmit(form) {
  if (!validateForm(form)) return;
  const formType = form.dataset.form;
  if (formType === "worker-register" || formType === "employer-register") {
    await startRegistration(form);
    return;
  }
  if (formType === "demo-account") {
    await createDemoAccount(form);
    return;
  }
  const button = form.querySelector('[type="submit"]');
  if (button) setButtonBusy(button, true);
  try {
    const fields = formDataObject(form);
    if (formType === "worker-login" || formType === "employer-login" || formType === "admin-login") {
      const role = formType.split("-")[0];
      await api.login(fields.phone, fields.password, role);
      showToast("Sign-in complete.", "success");
      window.setTimeout(() => {
        const returnTo = new URLSearchParams(window.location.search).get("returnTo");
        let safeReturnTo = null;
        if (returnTo?.startsWith("/") && !returnTo.startsWith("//")) {
          try {
            const candidate = new URL(returnTo, window.location.origin);
            if (candidate.origin === window.location.origin) {
              safeReturnTo = `${candidate.pathname}${candidate.search}${candidate.hash}`;
            }
          } catch {
            // Ignore malformed return destinations and use the role dashboard.
          }
        }
        window.location.href = safeReturnTo ?? (role === "worker" ? "/worker-dashboard.html"
          : role === "employer" ? "/employer-dashboard.html" : "/admin-dashboard.html");
      }, 450);
      return;
    }
    if (formType === "otp") {
      if (!otpChallengeId) {
        showToast("Send a one-time code first.", "error");
        return;
      }
      await api.verifyOtp(otpChallengeId, fields.code);
      otpChallengeId = null;
      showToast("Phone verification complete. You can now sign in.", "success");
      return;
    }
    if (formType === "password-recovery") {
      await finishPasswordRecovery(form, button);
      return;
    }
    if (formType === "password-change") {
      if (fields.newPassword !== fields.confirmPassword) {
        const confirm = form.querySelector('[name="confirmPassword"]');
        setFieldError(confirm, "Passwords do not match.");
        confirm.focus();
        return;
      }
      await api.changePassword(fields.currentPassword, fields.newPassword);
      form.reset();
      showToast("Password changed. Sign in again with your new password.", "success");
      window.setTimeout(() => {
        const role = document.documentElement.dataset.sessionRole
          ?? document.body.dataset.role
          ?? "worker";
        window.location.href = `/${role}-login.html`;
      }, 700);
      return;
    }
    if (formType === "job-search") {
      window.dispatchEvent(new CustomEvent("saathi:job-search", { detail: fields }));
      return;
    }
    if (formType === "worker-profile") {
      await api.updateWorkerProfile(workerProfilePayload(fields));
      showToast("Your worker profile was saved.", "success");
      return;
    }
    if (formType === "worker-photo") {
      const file = fields.file;
      if (!(file instanceof File) || !file.size) throw new Error("Choose a profile photo first.");
      await api.uploadWorkerPhoto(file);
      showToast("Your profile photo was uploaded.", "success");
      return;
    }
    if (formType === "create-job") {
      const job = await api.createJob(jobPostingPayload(fields));
      showToast("Job draft saved. Publish it from Manage jobs when ready.", "success");
      if (job?.id) sessionStorage.setItem("saathi:edit-job-id", job.id);
      return;
    }
    if (formType === "edit-job") {
      const jobId = sessionStorage.getItem("saathi:edit-job-id");
      if (!jobId) throw new Error("Choose a job from Manage jobs before editing.");
      await api.updateJob(jobId, jobPostingPayload(fields));
      showToast("Job changes saved.", "success");
      return;
    }
    if (formType === "employer-profile") {
      await api.updateEmployerProfile(employerProfilePayload(fields));
      showToast("Your employer profile was saved.", "success");
      return;
    }
    if (formType === "phone-verification") {
      if (form.dataset.challengeId && fields.code) {
        await api.confirmPhoneVerification(form.dataset.challengeId, fields.code);
        const status = document.querySelector("[data-phone-status]");
        if (status) {
          status.textContent = "Verified";
          status.className = "status-badge status-badge--success";
        }
        form.dataset.challengeId = "";
        form.querySelector("[data-phone-code-step]").hidden = true;
        showToast("Phone number verified.", "success");
        return;
      }
      const challenge = await api.requestPhoneVerification(fields.phoneNumber);
      form.dataset.challengeId = challenge.challengeId;
      const codeStep = form.querySelector("[data-phone-code-step]");
      if (codeStep) {
        codeStep.hidden = false;
        const code = codeStep.querySelector('[name="code"]');
        code.disabled = false;
        code.focus();
      }
      const hint = form.querySelector("[data-phone-code-hint]");
      if (hint) {
        hint.textContent = challenge.developmentCode
          ? `Development code: ${challenge.developmentCode}`
          : challenge.message || "If eligible, a code has been sent.";
      }
      showToast("Verification code requested.", "success");
      return;
    }
    if (formType === "identity-verification") {
      const result = await api.submitIdentityVerification({
        purpose: fields.purpose,
        consent: Boolean(fields.consent),
      });
      sessionStorage.setItem("saathi:identity-request-id", result.id);
      const evidenceForm = document.querySelector('[data-form="verification-evidence"]');
      if (evidenceForm) evidenceForm.hidden = false;
      form.hidden = true;
      showToast("Identity verification request submitted. Add evidence only if requested.", "success");
      window.dispatchEvent(new CustomEvent("saathi:verification-updated"));
      return;
    }
    if (formType === "verification-evidence") {
      const requestId = sessionStorage.getItem("saathi:identity-request-id");
      if (!requestId) throw new Error("Submit an identity verification request before uploading evidence.");
      const file = fields.file;
      if (!(file instanceof File) || !file.size) throw new Error("Choose an evidence file first.");
      await api.uploadIdentityEvidence(requestId, file);
      form.reset();
      showToast("Evidence uploaded privately.", "success");
      return;
    }
    if (formType === "admin-user-search") {
      window.dispatchEvent(new CustomEvent("saathi:admin-user-search", { detail: fields }));
      return;
    }
    if (formType === "report-submit") {
      const jobId = String(fields.jobId ?? "").trim();
      const userId = String(fields.userId ?? "").trim();
      if (jobId && userId) throw new Error("Choose either a job reference or a user reference, not both.");
      const result = await api.submitReport({
        ...(jobId ? { jobId } : {}),
        ...(userId ? { userId } : {}),
        category: fields.category,
        description: fields.description,
      });
      form.reset();
      showToast(`Report submitted${result?.id ? ` · ${String(result.id).slice(0, 8)}` : ""}.`, "success");
      window.dispatchEvent(new CustomEvent("saathi:report-submitted"));
      return;
    }
    throw new Error("This form is not connected to a backend endpoint.");
  } catch (error) {
    for (const fieldError of error.fieldErrors ?? []) {
      const input = form.elements.namedItem(fieldError.field?.split(".")[0]);
      if (input) setFieldError(input, "Please check this value.");
    }
    showToast(error.message || "Something went wrong. Please try again.", "error");
  } finally {
    if (button?.isConnected) setButtonBusy(button, false);
  }
}

export function initForms() {
  document.querySelectorAll("form[data-form]").forEach((form) => {
    form.addEventListener("submit", (event) => {
      event.preventDefault();
      handleSubmit(form);
    });
    form.querySelectorAll("input, select, textarea").forEach((input) => {
      input.addEventListener("input", () => clearFieldError(input));
      input.addEventListener("change", () => clearFieldError(input));
    });
  });
  document.querySelectorAll("[data-confirm-phone-code]").forEach((button) => {
    button.addEventListener("click", async () => {
      const form = button.closest('[data-form="phone-verification"]');
      const challengeId = form?.dataset.challengeId;
      const code = form?.querySelector('[name="code"]')?.value?.trim();
      if (!challengeId || !/^[0-9]{6}$/.test(code ?? "")) {
        showToast("Enter the six-digit verification code.", "error");
        return;
      }
      try {
        setButtonBusy(button, true, "Verifying…");
        await api.confirmPhoneVerification(challengeId, code);
        const status = document.querySelector("[data-phone-status]");
        if (status) {
          status.textContent = "Verified";
          status.className = "status-badge status-badge--success";
        }
        form.dataset.challengeId = "";
        form.querySelector("[data-phone-code-step]").hidden = true;
        showToast("Phone number verified.", "success");
      } catch (error) {
        showToast(error.message || "The code could not be verified.", "error");
      } finally {
        setButtonBusy(button, false);
      }
    });
  });
  document.querySelectorAll("[data-delete-worker-photo]").forEach((button) => {
    button.addEventListener("click", async () => {
      try {
        setButtonBusy(button, true, "Deleting…");
        await api.deleteWorkerPhoto();
        showToast("Your profile photo was deleted.", "success");
      } catch (error) {
        showToast(error.message || "The profile photo could not be deleted.", "error");
      } finally {
        setButtonBusy(button, false);
      }
    });
  });
  document.querySelectorAll("[data-confirm-inline-otp]").forEach((button) => {
    button.addEventListener("click", () => finishRegistration(button.closest("form[data-form]"), button));
  });
  document.querySelectorAll("[data-edit-registration]").forEach((button) => {
    button.addEventListener("click", () => {
      const form = button.closest("form[data-form]");
      pendingRegistrations.delete(form);
      form.querySelector("[data-otp-inline]").hidden = true;
      form.querySelector('[name="otpCode"]').disabled = true;
      form.querySelector("[data-registration-fields]").hidden = false;
      form.querySelector('[name="phone"]').focus();
    });
  });
  document.querySelectorAll("[data-request-otp]").forEach((button) => {
    button.addEventListener("click", () => requestStandaloneOtp(button));
  });
  document.querySelectorAll("[data-request-recovery-code]").forEach((button) => {
    button.addEventListener("click", () => requestRecoveryCode(button));
  });
}
