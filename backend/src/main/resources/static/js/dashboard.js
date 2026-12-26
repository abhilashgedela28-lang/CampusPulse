const AUTH_KEY = "campus_pulse_auth";

// Auth guard
function getAuth() {
  try {
    const raw = localStorage.getItem(AUTH_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

const auth = getAuth();
if (!auth || !auth.accessToken) {
  window.location.replace("/index.html");
}

function authHeaders(extra = {}) {
  return {
    Authorization: `${(auth && auth.tokenType) || "Bearer"} ${auth ? auth.accessToken : ""}`,
    ...extra
  };
}

async function extractApiError(res, fallback) {
  try {
    const text = await res.text();
    if (!text) return fallback;
    const data = JSON.parse(text);
    if (typeof data.message === "string" && data.message.trim()) return data.message;
    if (typeof data.error === "string" && data.error.trim()) return data.error;
    return fallback;
  } catch {
    return fallback;
  }
}

function handleUnauthorized() {
  localStorage.removeItem(AUTH_KEY);
  window.location.replace("/index.html?sessionExpired=1");
}

function formatDateTime(isoString) {
  if (!isoString) return "Recently";
  const d = new Date(isoString);
  if (Number.isNaN(d.getTime())) return String(isoString);
  return d.toLocaleString(undefined, {
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit"
  });
}

// Inline SVG placeholder generator for card images
function makePlaceholderImage(label, startHex, endHex) {
  const safeLabel = String(label || "Photo").replace(/[<>&"']/g, "");
  const svg = `
    <svg xmlns="http://www.w3.org/2000/svg" width="640" height="360" viewBox="0 0 640 360">
      <defs>
        <linearGradient id="g" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stop-color="${startHex}" />
          <stop offset="100%" stop-color="${endHex}" />
        </linearGradient>
      </defs>
      <rect width="640" height="360" fill="url(#g)" />
      <g fill="none" stroke="rgba(255,255,255,0.72)" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" transform="translate(284,116)">
        <rect x="0" y="10" width="72" height="54" rx="10" />
        <circle cx="24" cy="30" r="6" />
        <path d="M6 54l18-16 14 12 12-10 16 14" />
      </g>
      <text x="320" y="218" text-anchor="middle" fill="rgba(255,255,255,0.92)" font-family="Segoe UI, Arial, sans-serif" font-size="22" font-weight="600">${safeLabel}</text>
      <text x="320" y="246" text-anchor="middle" fill="rgba(255,255,255,0.7)" font-family="Segoe UI, Arial, sans-serif" font-size="14">Replace imageUrl to add photo</text>
    </svg>`.trim();
  return `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(svg)}`;
}

// Preview data for sections without backend REST endpoints yet
const CANTEENS = [
  {
    id: 1,
    name: "Main Block Canteen",
    category: "CANTEEN",
    building: "Academic Block A",
    floor: "Ground Floor",
    description: "Full meals, South Indian breakfast, snacks, and cold beverages.",
    capacity: 120,
    peoplePresent: 88,
    imageUrl: ""
  },
  {
    id: 2,
    name: "North Campus Food Court",
    category: "CANTEEN",
    building: "Student Center",
    floor: "1st Floor",
    description: "Multi-cuisine stalls with express lunch combos and juice bar.",
    capacity: 160,
    peoplePresent: 72,
    imageUrl: ""
  },
  {
    id: 3,
    name: "Engineering Cafe",
    category: "CAFE",
    building: "Innovation Block",
    floor: "Ground Floor",
    description: "Quick coffee, sandwiches, pastries, and outdoor seating.",
    capacity: 60,
    peoplePresent: 19,
    imageUrl: ""
  },
  {
    id: 4,
    name: "Hostel Mess Annex",
    category: "CANTEEN",
    building: "Hostel Complex",
    floor: "Ground Floor",
    description: "Late-evening snacks, tea, Maggi, and takeaway dinner boxes.",
    capacity: 90,
    peoplePresent: 48,
    imageUrl: ""
  }
];

const WIFI_SPOTS = [
  {
    id: 1,
    name: "Central Library Reading Hall",
    building: "Library Building",
    floor: "2nd Floor",
    ssid: "CampusPulse-Lib-5G",
    rating: 5,
    capacity: 100,
    peoplePresent: 42,
    description: "Fastest 5 GHz link on campus with power outlets at every desk.",
    imageUrl: ""
  },
  {
    id: 2,
    name: "Innovation Lab Lounge",
    building: "Engineering Block",
    floor: "3rd Floor",
    ssid: "CampusPulse-Eng-5G",
    rating: 5,
    capacity: 45,
    peoplePresent: 26,
    description: "Low-latency access ideal for video calls, builds, and large downloads.",
    imageUrl: ""
  },
  {
    id: 3,
    name: "Student Center Atrium",
    building: "Student Center",
    floor: "Ground Floor",
    ssid: "CampusPulse-Open",
    rating: 4,
    capacity: 80,
    peoplePresent: 54,
    description: "Reliable coverage for browsing and study groups; slightly busy at noon.",
    imageUrl: ""
  },
  {
    id: 4,
    name: "Quadrangle Garden Benches",
    building: "Outdoor Lawn",
    floor: "Outdoor",
    ssid: "CampusPulse-Lawn",
    rating: 3,
    capacity: 50,
    peoplePresent: 14,
    description: "Shaded outdoor seating with moderate signal near the east walkway.",
    imageUrl: ""
  }
];

let lostItems = [];
let lostSummary = { open: 0 };
let cashRequests = [];
let cashSummary = { open: 0, maxAmount: 500 };

const SECTION_META = {
  overview: {
    title: "Overview",
    subtitle: "Welcome back to Campus Pulse"
  },
  "lost-items": {
    title: "Lost Items",
    subtitle: "Live lost & found workflow backed by PostgreSQL"
  },
  canteens: {
    title: "Canteens",
    subtitle: "Campus dining spots and crowd occupancy levels"
  },
  "wifi-spots": {
    title: "WiFi Spots",
    subtitle: "Find reliable high-speed WiFi areas around campus"
  },
  "cash-exchange": {
    title: "UPI ↔ Cash",
    subtitle: "Live UPI ↔ Cash exchange workflow backed by PostgreSQL"
  }
};

// Elements
const sidebar = document.getElementById("sidebar");
const sidebarOverlay = document.getElementById("sidebarOverlay");
const menuBtn = document.getElementById("menuBtn");
const pageTitle = document.getElementById("pageTitle");
const pageSubtitle = document.getElementById("pageSubtitle");

const userAvatar = document.getElementById("userAvatar");
const sidebarEmail = document.getElementById("sidebarEmail");
const sidebarRole = document.getElementById("sidebarRole");
const overviewEmail = document.getElementById("overviewEmail");
const overviewRole = document.getElementById("overviewRole");
const overviewToken = document.getElementById("overviewToken");

const navLostCount = document.getElementById("navLostCount");
const navCanteenCount = document.getElementById("navCanteenCount");
const navWifiCount = document.getElementById("navWifiCount");
const navCashCount = document.getElementById("navCashCount");
const statLostCount = document.getElementById("statLostCount");
const statCanteenCount = document.getElementById("statCanteenCount");
const statWifiCount = document.getElementById("statWifiCount");
const statCashCount = document.getElementById("statCashCount");

const lostAlert = document.getElementById("lostAlert");
const lostItemsGrid = document.getElementById("lostItemsGrid");
const lostItemsEmpty = document.getElementById("lostItemsEmpty");
const lostSearch = document.getElementById("lostSearch");
const lostTypeFilter = document.getElementById("lostTypeFilter");
const lostStatusFilter = document.getElementById("lostStatusFilter");
const lostScopeFilter = document.getElementById("lostScopeFilter");

const canteensGrid = document.getElementById("canteensGrid");
const canteensEmpty = document.getElementById("canteensEmpty");
const canteenSearch = document.getElementById("canteenSearch");
const canteenCrowdFilter = document.getElementById("canteenCrowdFilter");

const wifiGrid = document.getElementById("wifiGrid");
const wifiEmpty = document.getElementById("wifiEmpty");
const wifiSearch = document.getElementById("wifiSearch");
const wifiRatingFilter = document.getElementById("wifiRatingFilter");

const cashAlert = document.getElementById("cashAlert");
const cashMaxAmountLabel = document.getElementById("cashMaxAmountLabel");
const cashGrid = document.getElementById("cashGrid");
const cashEmpty = document.getElementById("cashEmpty");
const cashSearch = document.getElementById("cashSearch");
const cashDirectionFilter = document.getElementById("cashDirectionFilter");
const cashStatusFilter = document.getElementById("cashStatusFilter");
const cashScopeFilter = document.getElementById("cashScopeFilter");

const reportModal = document.getElementById("reportModal");
const reportForm = document.getElementById("reportForm");
const submitReportBtn = document.getElementById("submitReportBtn");
const historyModal = document.getElementById("historyModal");
const historySubtitle = document.getElementById("historySubtitle");
const historyList = document.getElementById("historyList");
const cashModal = document.getElementById("cashModal");
const cashForm = document.getElementById("cashForm");
const submitCashBtn = document.getElementById("submitCashBtn");

const copyTokenBtn = document.getElementById("copyTokenBtn");
const apiResult = document.getElementById("apiResult");

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function showLostAlert(message, type = "error") {
  lostAlert.textContent = message;
  lostAlert.className = `inline-alert show ${type}`;
}

function clearLostAlert() {
  lostAlert.textContent = "";
  lostAlert.className = "inline-alert";
}

function createCardMedia(imageUrl, altText, placeholderLabel, startHex, endHex) {
  const wrap = el("div", "card-media");
  const img = el("img", "card-img");
  const fallback = makePlaceholderImage(placeholderLabel, startHex, endHex);

  img.src = imageUrl && imageUrl.trim() ? imageUrl.trim() : fallback;
  img.alt = altText;
  img.loading = "lazy";
  img.addEventListener("error", () => {
    if (img.src !== fallback) {
      img.src = fallback;
    }
  });

  wrap.appendChild(img);
  return wrap;
}

function getCrowdInfo(present, capacity) {
  const pct = capacity > 0 ? Math.min(100, Math.round((present / capacity) * 100)) : 0;
  if (pct >= 70) return { key: "BUSY", label: "Busy", cls: "busy", pct };
  if (pct >= 40) return { key: "MODERATE", label: "Moderate", cls: "moderate", pct };
  return { key: "LOW", label: "Low Crowd", cls: "low", pct };
}

// Populate user info
if (auth) {
  const email = auth.email || "user";
  const role = auth.role || "USER";
  userAvatar.textContent = email.charAt(0).toUpperCase();
  sidebarEmail.textContent = email;
  sidebarEmail.title = email;
  sidebarRole.textContent = role;
  overviewEmail.textContent = email;
  overviewRole.textContent = role;
  overviewToken.textContent = auth.accessToken || "";
}

function showCashAlert(message, type = "error") {
  cashAlert.textContent = message;
  cashAlert.className = `inline-alert show ${type}`;
}

function clearCashAlert() {
  cashAlert.textContent = "";
  cashAlert.className = "inline-alert";
}

function updateCounts() {
  navLostCount.textContent = String(lostSummary.open ?? 0);
  statLostCount.textContent = String(lostSummary.open ?? 0);
  navCanteenCount.textContent = String(CANTEENS.length);
  statCanteenCount.textContent = String(CANTEENS.length);
  navWifiCount.textContent = String(WIFI_SPOTS.length);
  statWifiCount.textContent = String(WIFI_SPOTS.length);
  navCashCount.textContent = String(cashSummary.open ?? 0);
  statCashCount.textContent = String(cashSummary.open ?? 0);

  if (cashSummary.maxAmount != null) {
    cashMaxAmountLabel.textContent = `₹${cashSummary.maxAmount}`;
    const amountInput = document.getElementById("cashAmount");
    amountInput.max = String(cashSummary.maxAmount);
    amountInput.placeholder = `e.g. 200 (max ${cashSummary.maxAmount})`;
  }
}

// Navigation
function closeMobileSidebar() {
  sidebar.classList.remove("open");
  sidebarOverlay.classList.remove("show");
}

function activateSection(sectionId) {
  const resolvedId = SECTION_META[sectionId] ? sectionId : "overview";
  const meta = SECTION_META[resolvedId];

  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.section === resolvedId);
  });
  document.querySelectorAll(".section").forEach((sec) => {
    sec.classList.toggle("active", sec.id === `section-${resolvedId}`);
  });

  pageTitle.textContent = meta.title;
  pageSubtitle.textContent = meta.subtitle;
  window.location.hash = resolvedId;
  closeMobileSidebar();
}

document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.addEventListener("click", () => activateSection(btn.dataset.section));
});

document.querySelectorAll("[data-goto]").forEach((btn) => {
  btn.addEventListener("click", () => activateSection(btn.dataset.goto));
});

menuBtn.addEventListener("click", () => {
  sidebar.classList.toggle("open");
  sidebarOverlay.classList.toggle("show");
});
sidebarOverlay.addEventListener("click", closeMobileSidebar);

// ---------- Lost & Found (Live Backend API) ----------

async function fetchLostSummary() {
  try {
    const res = await fetch("/api/lost-found/summary", { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) return;
    lostSummary = await res.json();
    updateCounts();
  } catch {
    // Keep last known summary count
  }
}

async function fetchLostItems() {
  const params = new URLSearchParams();
  const type = lostTypeFilter.value;
  const status = lostStatusFilter.value;
  const scope = lostScopeFilter.value;
  const q = lostSearch.value.trim();

  if (type !== "ALL") params.set("type", type);
  if (status !== "ALL") params.set("status", status);
  if (scope === "MINE") params.set("mine", "true");
  if (scope === "CLAIMED") params.set("claimedByMe", "true");
  if (q) params.set("q", q);

  const url = params.toString() ? `/api/lost-found?${params.toString()}` : "/api/lost-found";

  try {
    const res = await fetch(url, { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `Failed to load lost & found items (HTTP ${res.status}).`);
      showLostAlert(msg, "error");
      return;
    }
    lostItems = await res.json();
    renderLostItems();
  } catch {
    showLostAlert("Could not reach the server to load lost & found items.", "error");
  }
}

async function performLostAction(itemId, actionPath, label, askNote = false, method = "POST") {
  clearLostAlert();
  let body;
  if (askNote) {
    const note = window.prompt(`Optional note for "${label}":`, "");
    if (note === null) return;
    body = JSON.stringify({ note: note.trim() || null });
  }

  try {
    const headers = body
      ? authHeaders({ "Content-Type": "application/json" })
      : authHeaders();
    const res = await fetch(`/api/lost-found/${itemId}${actionPath}`, {
      method,
      headers,
      body
    });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `${label} failed (HTTP ${res.status}).`);
      showLostAlert(msg, "error");
      return;
    }
    showLostAlert(`${label} completed successfully.`, "success");
    await Promise.all([fetchLostItems(), fetchLostSummary()]);
  } catch {
    showLostAlert("Network error while updating item.", "error");
  }
}

async function openHistoryModal(item) {
  historySubtitle.textContent = `${item.title} (#${item.id})`;
  historyList.replaceChildren(el("div", "card-meta", "Loading history..."));
  historyModal.classList.add("show");

  try {
    const res = await fetch(`/api/lost-found/${item.id}/history`, { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      historyList.replaceChildren(el("div", "card-meta", "Failed to load status history."));
      return;
    }
    const entries = await res.json();
    historyList.replaceChildren();
    if (!entries.length) {
      historyList.appendChild(el("div", "card-meta", "No history entries yet."));
      return;
    }
    entries.forEach((entry) => {
      const row = el("div", "history-item");
      const top = el("div", "history-top");
      const transition = entry.fromStatus
        ? `${entry.fromStatus} → ${entry.toStatus}`
        : `CREATED → ${entry.toStatus}`;
      top.appendChild(el("span", "history-transition", transition));
      top.appendChild(el("span", "history-time", formatDateTime(entry.createdAt)));
      row.appendChild(top);
      row.appendChild(el("div", "history-actor", `By ${entry.changedByName} (${entry.changedByEmail})`));
      if (entry.note) {
        row.appendChild(el("div", "history-note", entry.note));
      }
      historyList.appendChild(row);
    });
  } catch {
    historyList.replaceChildren(el("div", "card-meta", "Network error loading history."));
  }
}

function closeHistoryModal() {
  historyModal.classList.remove("show");
}

document.getElementById("closeHistoryModalBtn").addEventListener("click", closeHistoryModal);
document.getElementById("doneHistoryBtn").addEventListener("click", closeHistoryModal);
historyModal.addEventListener("click", (e) => {
  if (e.target === historyModal) closeHistoryModal();
});

function renderLostItems() {
  lostItemsGrid.replaceChildren();
  lostItemsEmpty.classList.toggle("show", lostItems.length === 0);

  lostItems.forEach((item) => {
    const card = el("article", "item-card");
    const isLost = item.itemType === "LOST";
    card.appendChild(
      createCardMedia(
        item.imageUrl,
        item.title,
        isLost ? "Lost Item Photo" : "Found Item Photo",
        isLost ? "#f59e0b" : "#3b82f6",
        isLost ? "#ea580c" : "#0284c7"
      )
    );

    const body = el("div", "card-body");

    const header = el("div", "card-header");
    header.appendChild(el("h3", "card-title", item.title));
    header.appendChild(el("span", `badge ${item.itemType.toLowerCase()}`, item.itemType));
    body.appendChild(header);

    const location = item.locationText || item.placeName || "Location not specified";
    body.appendChild(el("div", "card-meta", `${location} • By ${item.reporterName || item.reporterEmail}`));
    body.appendChild(el("p", "card-desc", item.description || "No additional details provided."));

    const badges = el("div", "badge-row");
    badges.appendChild(el("span", `badge ${item.status.toLowerCase()}`, item.status));
    body.appendChild(badges);

    if (item.claimedByEmail) {
      const claimInfo = el(
        "div",
        "claim-meta",
        `Claimed by ${item.claimedByName || item.claimedByEmail}${item.claimNote ? ` — "${item.claimNote}"` : ""}`
      );
      body.appendChild(claimInfo);
    }

    const footer = el("div", "card-footer");
    footer.appendChild(el("span", "", formatDateTime(item.occurredAt || item.createdAt)));

    const actions = el("div", "card-actions");

    if (item.canClaim) {
      const btn = el("button", "btn-link", "Claim");
      btn.type = "button";
      btn.addEventListener("click", () => performLostAction(item.id, "/claim", "Claim", true));
      actions.appendChild(btn);
    }
    if (item.canRelease) {
      const btn = el("button", "btn-link", "Release");
      btn.type = "button";
      btn.addEventListener("click", () => performLostAction(item.id, "/release", "Release claim", true));
      actions.appendChild(btn);
    }
    if (item.canReturn) {
      const btn = el("button", "btn-link", "Mark Returned");
      btn.type = "button";
      btn.addEventListener("click", () => performLostAction(item.id, "/return", "Mark returned", true));
      actions.appendChild(btn);
    }
    if (item.canClose) {
      const btn = el("button", "btn-link", "Close");
      btn.type = "button";
      btn.addEventListener("click", () => performLostAction(item.id, "/close", "Close report", true));
      actions.appendChild(btn);
    }
    if (item.canReopen) {
      const btn = el("button", "btn-link", "Reopen");
      btn.type = "button";
      btn.addEventListener("click", () => performLostAction(item.id, "/reopen", "Reopen report", true));
      actions.appendChild(btn);
    }

    const histBtn = el("button", "btn-link", "History");
    histBtn.type = "button";
    histBtn.addEventListener("click", () => openHistoryModal(item));
    actions.appendChild(histBtn);

    if (item.canDelete) {
      const delBtn = el("button", "btn-link danger", "Delete");
      delBtn.type = "button";
      delBtn.addEventListener("click", () => {
        if (!window.confirm(`Delete "${item.title}"?`)) return;
        performLostAction(item.id, "", "Delete", false, "DELETE");
      });
      actions.appendChild(delBtn);
    }

    footer.appendChild(actions);
    body.appendChild(footer);
    card.appendChild(body);
    lostItemsGrid.appendChild(card);
  });
}

let searchTimer = null;
lostSearch.addEventListener("input", () => {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(fetchLostItems, 220);
});
lostTypeFilter.addEventListener("change", fetchLostItems);
lostStatusFilter.addEventListener("change", fetchLostItems);
lostScopeFilter.addEventListener("change", fetchLostItems);

// Report Lost/Found modal handlers
function openReportModal() {
  clearLostAlert();
  reportModal.classList.add("show");
  document.getElementById("itemTitle").focus();
}

function closeReportModal() {
  reportModal.classList.remove("show");
  reportForm.reset();
}

document.getElementById("openReportModalBtn").addEventListener("click", openReportModal);
document.getElementById("closeReportModalBtn").addEventListener("click", closeReportModal);
document.getElementById("cancelReportBtn").addEventListener("click", closeReportModal);
reportModal.addEventListener("click", (e) => {
  if (e.target === reportModal) closeReportModal();
});

reportForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!reportForm.reportValidity()) return;

  submitReportBtn.disabled = true;
  submitReportBtn.textContent = "Submitting...";

  try {
    const res = await fetch("/api/lost-found", {
      method: "POST",
      headers: authHeaders({ "Content-Type": "application/json" }),
      body: JSON.stringify({
        itemType: document.getElementById("itemType").value,
        title: document.getElementById("itemTitle").value.trim(),
        locationText: document.getElementById("itemLocation").value.trim(),
        description: document.getElementById("itemDescription").value.trim() || null,
        imageUrl: document.getElementById("itemImageUrl").value.trim() || null
      })
    });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `Failed to report item (HTTP ${res.status}).`);
      showLostAlert(msg, "error");
      closeReportModal();
      return;
    }

    closeReportModal();
    showLostAlert("Item reported and saved to database.", "success");
    await Promise.all([fetchLostItems(), fetchLostSummary()]);
  } catch {
    showLostAlert("Network error while creating item.", "error");
  } finally {
    submitReportBtn.disabled = false;
    submitReportBtn.textContent = "Submit Item";
  }
});

// ---------- Canteens (Preview) ----------

function renderCanteens() {
  const query = canteenSearch.value.trim().toLowerCase();
  const crowdFilter = canteenCrowdFilter.value;

  const filtered = CANTEENS.filter((place) => {
    const crowd = getCrowdInfo(place.peoplePresent, place.capacity);
    const matchesCrowd = crowdFilter === "ALL" || crowd.key === crowdFilter;
    const haystack = `${place.name} ${place.building} ${place.floor} ${place.description}`.toLowerCase();
    return matchesCrowd && haystack.includes(query);
  });

  canteensGrid.replaceChildren();
  canteensEmpty.classList.toggle("show", filtered.length === 0);

  filtered.forEach((place) => {
    const crowd = getCrowdInfo(place.peoplePresent, place.capacity);
    const card = el("article", "item-card");
    card.appendChild(
      createCardMedia(
        place.imageUrl,
        place.name,
        place.category === "CAFE" ? "Campus Cafe Photo" : "Canteen Photo",
        "#10b981",
        "#0d9488"
      )
    );

    const body = el("div", "card-body");

    const header = el("div", "card-header");
    header.appendChild(el("h3", "card-title", place.name));
    header.appendChild(el("span", `badge ${crowd.cls}`, crowd.label));
    body.appendChild(header);

    body.appendChild(el("div", "card-meta", `${place.building} • ${place.floor}`));
    body.appendChild(el("p", "card-desc", place.description));

    const meter = el("div", "meter");
    const labels = el("div", "meter-labels");
    labels.appendChild(el("span", "", `Occupancy: ${place.peoplePresent} / ${place.capacity}`));
    labels.appendChild(el("span", "", `${crowd.pct}%`));
    const track = el("div", "meter-track");
    const fill = el("div", `meter-fill ${crowd.cls}`);
    fill.style.width = `${crowd.pct}%`;
    track.appendChild(fill);
    meter.append(labels, track);
    body.appendChild(meter);

    card.appendChild(body);
    canteensGrid.appendChild(card);
  });
}

canteenSearch.addEventListener("input", renderCanteens);
canteenCrowdFilter.addEventListener("change", renderCanteens);

// ---------- WiFi Spots (Preview) ----------

function renderWifiSpots() {
  const query = wifiSearch.value.trim().toLowerCase();
  const minRating = Number(wifiRatingFilter.value);

  const filtered = WIFI_SPOTS.filter((spot) => {
    const matchesRating = spot.rating >= minRating;
    const haystack = `${spot.name} ${spot.building} ${spot.floor} ${spot.ssid} ${spot.description}`.toLowerCase();
    return matchesRating && haystack.includes(query);
  });

  wifiGrid.replaceChildren();
  wifiEmpty.classList.toggle("show", filtered.length === 0);

  filtered.forEach((spot) => {
    const crowd = getCrowdInfo(spot.peoplePresent, spot.capacity);
    const card = el("article", "item-card");
    card.appendChild(
      createCardMedia(spot.imageUrl, spot.name, "WiFi Spot Photo", "#2563eb", "#4f46e5")
    );

    const body = el("div", "card-body");

    const header = el("div", "card-header");
    header.appendChild(el("h3", "card-title", spot.name));
    const starText = "★".repeat(spot.rating) + "☆".repeat(5 - spot.rating);
    const stars = el("span", "stars", starText);
    stars.setAttribute("aria-label", `${spot.rating} out of 5 stars`);
    header.appendChild(stars);
    body.appendChild(header);

    body.appendChild(el("div", "card-meta", `${spot.building} • ${spot.floor}`));

    const badges = el("div", "badge-row");
    badges.appendChild(el("span", "ssid-pill", spot.ssid));
    badges.appendChild(el("span", `badge ${crowd.cls}`, crowd.label));
    body.appendChild(badges);

    body.appendChild(el("p", "card-desc", spot.description));

    const meter = el("div", "meter");
    const labels = el("div", "meter-labels");
    labels.appendChild(el("span", "", `Seats used: ${spot.peoplePresent} / ${spot.capacity}`));
    labels.appendChild(el("span", "", `${crowd.pct}%`));
    const track = el("div", "meter-track");
    const fill = el("div", `meter-fill ${crowd.cls}`);
    fill.style.width = `${crowd.pct}%`;
    track.appendChild(fill);
    meter.append(labels, track);
    body.appendChild(meter);

    card.appendChild(body);
    wifiGrid.appendChild(card);
  });
}

wifiSearch.addEventListener("input", renderWifiSpots);
wifiRatingFilter.addEventListener("change", renderWifiSpots);

// ---------- UPI <-> Cash (Live Backend API) ----------

async function fetchCashSummary() {
  try {
    const res = await fetch("/api/cash-requests/summary", { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) return;
    cashSummary = await res.json();
    updateCounts();
  } catch {
    // Keep last known summary count
  }
}

async function fetchCashRequests() {
  const params = new URLSearchParams();
  const direction = cashDirectionFilter.value;
  const status = cashStatusFilter.value;
  const scope = cashScopeFilter.value;
  const q = cashSearch.value.trim();

  if (direction !== "ALL") params.set("direction", direction);
  if (status !== "ALL") params.set("status", status);
  if (scope === "MINE") params.set("mine", "true");
  if (scope === "ACCEPTED") params.set("acceptedByMe", "true");
  if (q) params.set("q", q);

  const url = params.toString() ? `/api/cash-requests?${params.toString()}` : "/api/cash-requests";

  try {
    const res = await fetch(url, { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `Failed to load cash requests (HTTP ${res.status}).`);
      showCashAlert(msg, "error");
      return;
    }
    cashRequests = await res.json();
    renderCashRequests();
  } catch {
    showCashAlert("Could not reach the server to load cash requests.", "error");
  }
}

async function performCashAction(reqId, actionPath, label, askNote = false, method = "POST") {
  clearCashAlert();
  let body;
  if (askNote) {
    const note = window.prompt(`Optional note for "${label}":`, "");
    if (note === null) return;
    body = JSON.stringify({ note: note.trim() || null });
  }

  try {
    const headers = body
      ? authHeaders({ "Content-Type": "application/json" })
      : authHeaders();
    const res = await fetch(`/api/cash-requests/${reqId}${actionPath}`, {
      method,
      headers,
      body
    });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `${label} failed (HTTP ${res.status}).`);
      showCashAlert(msg, "error");
      return;
    }
    showCashAlert(`${label} completed successfully.`, "success");
    await Promise.all([fetchCashRequests(), fetchCashSummary()]);
  } catch {
    showCashAlert("Network error while updating request.", "error");
  }
}

async function openCashHistoryModal(req) {
  const dirLabel = req.direction === "UPI_TO_CASH" ? "UPI → Cash" : "Cash → UPI";
  historySubtitle.textContent = `${dirLabel} ₹${req.amount} (#${req.id})`;
  historyList.replaceChildren(el("div", "card-meta", "Loading history..."));
  historyModal.classList.add("show");

  try {
    const res = await fetch(`/api/cash-requests/${req.id}/history`, { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      historyList.replaceChildren(el("div", "card-meta", "Failed to load status history."));
      return;
    }
    const entries = await res.json();
    historyList.replaceChildren();
    if (!entries.length) {
      historyList.appendChild(el("div", "card-meta", "No history entries yet."));
      return;
    }
    entries.forEach((entry) => {
      const row = el("div", "history-item");
      const top = el("div", "history-top");
      const transition = entry.fromStatus
        ? `${entry.fromStatus} → ${entry.toStatus}`
        : `CREATED → ${entry.toStatus}`;
      top.appendChild(el("span", "history-transition", transition));
      top.appendChild(el("span", "history-time", formatDateTime(entry.createdAt)));
      row.appendChild(top);
      row.appendChild(el("div", "history-actor", `By ${entry.changedByName} (${entry.changedByEmail})`));
      if (entry.note) {
        row.appendChild(el("div", "history-note", entry.note));
      }
      historyList.appendChild(row);
    });
  } catch {
    historyList.replaceChildren(el("div", "card-meta", "Network error loading history."));
  }
}

function renderCashRequests() {
  cashGrid.replaceChildren();
  cashEmpty.classList.toggle("show", cashRequests.length === 0);

  cashRequests.forEach((req) => {
    const isUpiToCash = req.direction === "UPI_TO_CASH";
    const dirLabel = isUpiToCash ? "UPI → Cash" : "Cash → UPI";
    const dirCls = isUpiToCash ? "upi-to-cash" : "cash-to-upi";

    const card = el("article", "item-card");
    card.appendChild(
      createCardMedia(
        req.imageUrl,
        `${dirLabel} ₹${req.amount}`,
        isUpiToCash ? "UPI to Cash Request" : "Cash to UPI Request",
        isUpiToCash ? "#7c3aed" : "#0284c7",
        isUpiToCash ? "#4f46e5" : "#2563eb"
      )
    );

    const body = el("div", "card-body");

    const header = el("div", "card-header");
    header.appendChild(el("div", "amount-tag", `₹${req.amount}`));
    header.appendChild(el("span", `badge ${dirCls}`, dirLabel));
    body.appendChild(header);

    const meetupText = req.meetupLocation ? `${req.meetupLocation} • ` : "";
    body.appendChild(el("div", "card-meta", `${meetupText}By ${req.requesterName || req.requesterEmail}`));
    body.appendChild(el("p", "card-desc", req.purpose));

    const badges = el("div", "badge-row");
    badges.appendChild(el("span", `badge ${req.status.toLowerCase()}`, req.status));
    if (req.expired) {
      badges.appendChild(el("span", "badge cancelled", "EXPIRED"));
    }
    body.appendChild(badges);

    if (req.acceptedByEmail) {
      const acceptInfo = el(
        "div",
        "claim-meta",
        `Accepted by ${req.acceptedByName || req.acceptedByEmail}${req.acceptNote ? ` — "${req.acceptNote}"` : ""}`
      );
      body.appendChild(acceptInfo);
    }

    const footer = el("div", "card-footer");
    footer.appendChild(el("span", "", `Expires ${formatDateTime(req.expiresAt)}`));

    const actions = el("div", "card-actions");

    if (req.canAccept) {
      const btn = el("button", "btn-link", "Accept");
      btn.type = "button";
      btn.addEventListener("click", () => performCashAction(req.id, "/accept", "Accept request", true));
      actions.appendChild(btn);
    }
    if (req.canRelease) {
      const btn = el("button", "btn-link", "Release");
      btn.type = "button";
      btn.addEventListener("click", () => performCashAction(req.id, "/release", "Release acceptance", true));
      actions.appendChild(btn);
    }
    if (req.canComplete) {
      const btn = el("button", "btn-link", "Mark Completed");
      btn.type = "button";
      btn.addEventListener("click", () => performCashAction(req.id, "/complete", "Complete exchange", true));
      actions.appendChild(btn);
    }
    if (req.canCancel) {
      const btn = el("button", "btn-link danger", "Cancel");
      btn.type = "button";
      btn.addEventListener("click", () => performCashAction(req.id, "/cancel", "Cancel request", true));
      actions.appendChild(btn);
    }
    if (req.canReopen) {
      const btn = el("button", "btn-link", "Reopen");
      btn.type = "button";
      btn.addEventListener("click", () => performCashAction(req.id, "/reopen", "Reopen request", true));
      actions.appendChild(btn);
    }

    const histBtn = el("button", "btn-link", "History");
    histBtn.type = "button";
    histBtn.addEventListener("click", () => openCashHistoryModal(req));
    actions.appendChild(histBtn);

    if (req.canDelete) {
      const delBtn = el("button", "btn-link danger", "Delete");
      delBtn.type = "button";
      delBtn.addEventListener("click", () => {
        if (!window.confirm(`Delete ₹${req.amount} request?`)) return;
        performCashAction(req.id, "", "Delete", false, "DELETE");
      });
      actions.appendChild(delBtn);
    }

    footer.appendChild(actions);
    body.appendChild(footer);
    card.appendChild(body);
    cashGrid.appendChild(card);
  });
}

let cashSearchTimer = null;
cashSearch.addEventListener("input", () => {
  clearTimeout(cashSearchTimer);
  cashSearchTimer = setTimeout(fetchCashRequests, 220);
});
cashDirectionFilter.addEventListener("change", fetchCashRequests);
cashStatusFilter.addEventListener("change", fetchCashRequests);
cashScopeFilter.addEventListener("change", fetchCashRequests);

function openCashModal() {
  clearCashAlert();
  cashModal.classList.add("show");
  document.getElementById("cashAmount").focus();
}

function closeCashModal() {
  cashModal.classList.remove("show");
  cashForm.reset();
}

document.getElementById("openCashModalBtn").addEventListener("click", openCashModal);
document.getElementById("closeCashModalBtn").addEventListener("click", closeCashModal);
document.getElementById("cancelCashBtn").addEventListener("click", closeCashModal);
cashModal.addEventListener("click", (e) => {
  if (e.target === cashModal) closeCashModal();
});

cashForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!cashForm.reportValidity()) return;

  submitCashBtn.disabled = true;
  submitCashBtn.textContent = "Posting...";

  try {
    const res = await fetch("/api/cash-requests", {
      method: "POST",
      headers: authHeaders({ "Content-Type": "application/json" }),
      body: JSON.stringify({
        direction: document.getElementById("cashDirection").value,
        amount: Number(document.getElementById("cashAmount").value),
        meetupLocation: document.getElementById("cashMeetup").value.trim() || null,
        purpose: document.getElementById("cashPurpose").value.trim(),
        imageUrl: document.getElementById("cashImageUrl").value.trim() || null
      })
    });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    if (!res.ok) {
      const msg = await extractApiError(res, `Failed to post request (HTTP ${res.status}).`);
      showCashAlert(msg, "error");
      closeCashModal();
      return;
    }

    closeCashModal();
    showCashAlert("Request posted and saved to database.", "success");
    await Promise.all([fetchCashRequests(), fetchCashSummary()]);
  } catch {
    showCashAlert("Network error while posting request.", "error");
  } finally {
    submitCashBtn.disabled = false;
    submitCashBtn.textContent = "Post Request";
  }
});

// Token copy & live API checks
copyTokenBtn.addEventListener("click", async () => {
  if (!auth || !auth.accessToken) return;
  try {
    await navigator.clipboard.writeText(auth.accessToken);
    copyTokenBtn.textContent = "Copied!";
    setTimeout(() => { copyTokenBtn.textContent = "Copy Token"; }, 1400);
  } catch {
    copyTokenBtn.textContent = "Failed";
    setTimeout(() => { copyTokenBtn.textContent = "Copy Token"; }, 1400);
  }
});

async function callProtected(path) {
  apiResult.textContent = `GET ${path} -> Loading...`;
  apiResult.classList.add("show");

  try {
    const res = await fetch(path, { headers: authHeaders() });
    if (res.status === 401) {
      handleUnauthorized();
      return;
    }
    const body = await res.text();
    apiResult.textContent = `GET ${path} -> HTTP ${res.status}\n${body || "(empty response)"}`;
  } catch {
    apiResult.textContent = `GET ${path} -> Network error`;
  }
}

document.getElementById("testMeBtn").addEventListener("click", () => callProtected("/test/me"));
document.getElementById("testAdminBtn").addEventListener("click", () => callProtected("/test/admin"));

// Logout
document.getElementById("logoutBtn").addEventListener("click", () => {
  localStorage.removeItem(AUTH_KEY);
  window.location.href = "/index.html?loggedOut=1";
});

// Initialize
updateCounts();
renderCanteens();
renderWifiSpots();
if (auth && auth.accessToken) {
  fetchLostSummary();
  fetchLostItems();
  fetchCashSummary();
  fetchCashRequests();
}

const initialHash = window.location.hash.replace("#", "");
activateSection(SECTION_META[initialHash] ? initialHash : "overview");
