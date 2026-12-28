import { mountShell } from "./app-shell.js";
import { initForms } from "./forms.js";
import { initPage } from "./pages.js";

async function startApplication() {
  // Bind form handlers before awaiting the session request so fast submissions
  // cannot fall through to the browser's native GET behavior.
  initForms();
  const allowed = await mountShell();
  if (!allowed) return;
  await initPage();
}

startApplication();
