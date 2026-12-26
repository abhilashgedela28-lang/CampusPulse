const STORAGE_KEY = "campus_pulse_auth";

const tabLogin = document.getElementById("tabLogin");
const tabRegister = document.getElementById("tabRegister");
const panelLogin = document.getElementById("panelLogin");
const panelRegister = document.getElementById("panelRegister");
const alertBox = document.getElementById("alertBox");

const loginForm = document.getElementById("loginForm");
const loginEmail = document.getElementById("loginEmail");
const loginPassword = document.getElementById("loginPassword");
const loginSubmit = document.getElementById("loginSubmit");

const registerForm = document.getElementById("registerForm");
const regName = document.getElementById("regName");
const regEmail = document.getElementById("regEmail");
const regDept = document.getElementById("regDept");
const regPassword = document.getElementById("regPassword");
const registerSubmit = document.getElementById("registerSubmit");

function showAlert(message, type = "error") {
  alertBox.textContent = message;
  alertBox.className = `alert show ${type}`;
}

function clearAlert() {
  alertBox.textContent = "";
  alertBox.className = "alert";
}

function setTab(mode, keepAlert = false) {
  if (!keepAlert) clearAlert();
  const isLogin = mode === "login";

  tabLogin.classList.toggle("active", isLogin);
  tabLogin.setAttribute("aria-selected", String(isLogin));
  tabRegister.classList.toggle("active", !isLogin);
  tabRegister.setAttribute("aria-selected", String(!isLogin));

  panelLogin.classList.toggle("active", isLogin);
  panelRegister.classList.toggle("active", !isLogin);
}

function getStoredAuth() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

async function extractErrorMessage(res, fallback) {
  try {
    const text = await res.text();
    if (!text) return fallback;
    const data = JSON.parse(text);
    if (typeof data.message === "string" && data.message.trim()) return data.message;
    if (typeof data.detail === "string" && data.detail.trim()) return data.detail;
    if (Array.isArray(data.errors) && data.errors.length > 0) {
      return data.errors.map((e) => e.defaultMessage || e.message || String(e)).join("; ");
    }
    if (typeof data.error === "string" && data.error.trim()) return data.error;
    return fallback;
  } catch {
    return fallback;
  }
}

// Redirect to dashboard if already logged in
const existingAuth = getStoredAuth();
if (existingAuth && existingAuth.accessToken) {
  window.location.replace("/dashboard.html");
}

// Show message passed back from logout if any
const params = new URLSearchParams(window.location.search);
if (params.get("loggedOut") === "1") {
  showAlert("You have been logged out.", "success");
  window.history.replaceState({}, "", window.location.pathname);
} else if (params.get("sessionExpired") === "1") {
  showAlert("Session expired. Please sign in again.", "error");
  window.history.replaceState({}, "", window.location.pathname);
}

// Tab navigation
tabLogin.addEventListener("click", () => setTab("login"));
tabRegister.addEventListener("click", () => setTab("register"));
document.getElementById("goToRegister").addEventListener("click", () => setTab("register"));
document.getElementById("goToLogin").addEventListener("click", () => setTab("login"));

// Password show/hide toggles
document.querySelectorAll(".toggle-pw").forEach((btn) => {
  btn.addEventListener("click", () => {
    const input = document.getElementById(btn.dataset.target);
    const hidden = input.type === "password";
    input.type = hidden ? "text" : "password";
    btn.textContent = hidden ? "Hide" : "Show";
  });
});

// Login handler
loginForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  clearAlert();
  if (!loginForm.reportValidity()) return;

  loginSubmit.disabled = true;
  loginSubmit.textContent = "Signing in...";

  try {
    const res = await fetch("/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: loginEmail.value.trim(),
        password: loginPassword.value
      })
    });

    if (!res.ok) {
      const fallback = res.status === 401
        ? "Invalid email or password."
        : `Login failed (HTTP ${res.status}).`;
      const msg = await extractErrorMessage(res, fallback);
      showAlert(msg, "error");
      return;
    }

    const data = await res.json();
    localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
    window.location.href = "/dashboard.html";
  } catch {
    showAlert("Could not reach the server. Make sure the backend is running.", "error");
  } finally {
    loginSubmit.disabled = false;
    loginSubmit.textContent = "Sign In";
  }
});

// Register handler
registerForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  clearAlert();
  if (!registerForm.reportValidity()) return;

  const deptId = Number(regDept.value);
  if (!Number.isInteger(deptId) || deptId < 1) {
    showAlert("Please enter a valid numeric Department ID.", "error");
    regDept.focus();
    return;
  }

  registerSubmit.disabled = true;
  registerSubmit.textContent = "Creating account...";

  try {
    const res = await fetch("/auth/register", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        fullName: regName.value.trim(),
        email: regEmail.value.trim(),
        password: regPassword.value,
        departmentId: deptId
      })
    });

    if (!res.ok) {
      const fallback = res.status === 409
        ? "That email is already registered."
        : `Registration failed (HTTP ${res.status}).`;
      const msg = await extractErrorMessage(res, fallback);
      showAlert(msg, "error");
      return;
    }

    const data = await res.json();
    const registeredEmail = data.email || regEmail.value.trim();
    registerForm.reset();
    loginEmail.value = registeredEmail;
    setTab("login", true);
    showAlert(`Account created for ${registeredEmail}. You can now sign in.`, "success");
    loginPassword.focus();
  } catch {
    showAlert("Could not reach the server. Make sure the backend is running.", "error");
  } finally {
    registerSubmit.disabled = false;
    registerSubmit.textContent = "Create Account";
  }
});

