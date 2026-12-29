/*
 * Analitik Frontend
 * This file keeps the existing dashboard design and adds working UI flows.
 * Demo mode is intentionally local-only. Database operations require sign-in.
 */

const API = "";
const DEMO_STORAGE_KEY = "analitik_demo_workspace_v1";
const TOKEN_KEY = "analitik_token";
const AI_CONVERSATIONS_API = "/api/agent/conversations";
const aiChatState = {
  assistant: { conversationId: null, conversations: [], history: [], busy: false },
  agent: { conversationId: null, conversations: [], history: [], busy: false }
};
let dashboardData = null;
let currentPage = "Overview";
let currentTransactions = [];

function token() {
  return localStorage.getItem(TOKEN_KEY);
}

function isDemoMode() {
  return !token();
}

function authHeaders(json = true) {
  const headers = {};
  if (token()) headers.Authorization = `Bearer ${token()}`;
  if (json) headers["Content-Type"] = "application/json";
  return headers;
}

async function api(path, options = {}) {
  let response;
  try {
    response = await fetch(API + path, {
      ...options,
      headers: { ...authHeaders(!(options.body instanceof FormData)), ...(options.headers || {}) }
    });
  } catch (_) {
    throw new Error("Не вдалося зв’язатися із сервером. Перевір підключення та спробуй ще раз.");
  }

  if (response.status === 401) {
    throw new Error("Сесія завершилася. Увійди ще раз.");
  }
  if (response.status === 403) {
    throw new Error("У цього облікового запису немає доступу до цієї дії.");
  }
  if (!response.ok) {
    const messages = {
      400: "Перевір введені дані та спробуй ще раз.",
      404: "Запитаний ресурс не знайдено.",
      409: "Цю дію неможливо виконати через поточний стан даних.",
      423: "Обліковий запис тимчасово заблоковано.",
      429: "Забагато спроб. Спробуй пізніше."
    };
    const message = response.status >= 500
      ? "Помилка на сервері. Спробуй пізніше."
      : (messages[response.status] || "Не вдалося виконати запит. Спробуй ще раз.");
    throw new Error(message);
  }

  if (response.status === 204) return null;
  const text = await response.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch (_) {
    throw new Error("Сервер повернув некоректну відповідь. Спробуй пізніше.");
  }
}

function toast(message) {
  let element = document.getElementById("toast");
  if (!element) {
    element = document.createElement("div");
    element.id = "toast";
    element.className = "toast";
    document.body.appendChild(element);
  }
  element.textContent = message;
  element.classList.add("show");
  clearTimeout(window.__toastTimer);
  window.__toastTimer = setTimeout(() => element.classList.remove("show"), 3200);
}

function money(value, currency = "USD") {
  const amount = Number(value || 0);
  try {
    return new Intl.NumberFormat("uk-UA", {
      style: "currency",
      currency: currency || "USD",
      maximumFractionDigits: 2
    }).format(amount);
  } catch (_) {
    return `${amount.toLocaleString("uk-UA")} ${currency || ""}`;
  }
}

function changeText(value) {
  const number = Number(value || 0);
  return `${number >= 0 ? "↗" : "↘"} ${Math.abs(number).toFixed(1)}%`;
}

function setText(id, value) {
  const element = document.getElementById(id);
  if (element) element.textContent = value ?? "";
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, character => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[character]);
}

function readDemoState() {
  try {
    const parsed = JSON.parse(localStorage.getItem(DEMO_STORAGE_KEY) || "{}");
    return {
      companies: Array.isArray(parsed.companies) ? parsed.companies : [],
      transactions: Array.isArray(parsed.transactions) ? parsed.transactions : [],
      selectedCompanyId: parsed.selectedCompanyId || null
    };
  } catch (_) {
    return { companies: [], transactions: [], selectedCompanyId: null };
  }
}

function writeDemoState(state) {
  localStorage.setItem(DEMO_STORAGE_KEY, JSON.stringify(state));
}

function selectedCompanyId() {
  const select = document.getElementById("companySelect");
  if (select?.value) return select.value;
  if (isDemoMode()) return readDemoState().selectedCompanyId;
  return dashboardData?.companyId || null;
}

function renderCompanies(companies = [], selectedId = null) {
  const select = document.getElementById("companySelect");
  if (!select) return;

  select.innerHTML = "";
  if (!companies.length) {
    select.add(new Option("No companies yet", ""));
    return;
  }

  companies.forEach(company => {
    select.add(new Option(`◈  ${company.name}`, company.id));
  });

  const wanted = String(selectedId || companies[0].id);
  select.value = companies.some(company => String(company.id) === wanted)
    ? wanted
    : String(companies[0].id);
}

function renderTransactions(items = [], currency = "USD") {
  const tbody = document.getElementById("recentTransactions");
  if (!tbody) return;

  if (!items.length) {
    tbody.innerHTML = '<tr><td colspan="4">Поки немає транзакцій.</td></tr>';
    return;
  }

  tbody.innerHTML = items.slice(0, 8).map(transaction => {
    const income = transaction.type === "INCOME";
    const amount = `${income ? "+" : "−"}${money(transaction.amount, transaction.currency || currency)}`;
    const rawDate = transaction.date || transaction.transactionDate;
    const date = rawDate
      ? new Date(`${String(rawDate).slice(0, 10)}T00:00:00`).toLocaleDateString("uk-UA")
      : "—";
    const description = transaction.description || "Транзакція";
    const category = transaction.category || transaction.categoryName || "Без категорії";
    return `<tr>
      <td><div class="tx"><div class="txico">${income ? "↗" : "↘"}</div><div>
        <strong>${escapeHtml(description)}</strong><small>${escapeHtml(category)}</small>
      </div></div></td>
      <td>${escapeHtml(date)}</td>
      <td><span class="status">Збережено</span></td>
      <td class="text-right ${income ? "amount-in" : "amount-out"}">${escapeHtml(amount)}</td>
    </tr>`;
  }).join("");
}

function renderBreakdown(items = [], total = 0, currency = "USD") {
  const list = document.getElementById("expenseBreakdown");
  if (!list) return;

  if (!items.length) {
    list.innerHTML = '<div class="cat"><span>Витрат поки немає.</span></div>';
    const center = document.querySelector(".donut-center strong");
    if (center) center.textContent = money(total, currency);
    return;
  }

  const colors = ["#8deaff", "#b4a5ff", "#8bf2c6", "#f4ce8c", "#ff9eb2"];
  list.innerHTML = items.slice(0, 5).map((item, index) => `
    <div class="cat"><i class="c${index % colors.length}"></i>
      <span>${escapeHtml(item.category)}<br><small>${Number(item.percent || 0).toFixed(1)}% витрат</small></span>
      <b>${escapeHtml(money(item.amount, currency))}</b>
    </div>`).join("");

  const sum = items.reduce((value, item) => value + Number(item.amount || 0), 0);
  let cursor = 0;
  const stops = items.slice(0, 5).map((item, index) => {
    const start = cursor;
    cursor += sum ? Number(item.amount || 0) / sum * 100 : 0;
    return `${colors[index % colors.length]} ${start}% ${cursor}%`;
  });
  const donut = document.querySelector(".donut");
  if (donut && stops.length) donut.style.background = `conic-gradient(${stops.join(",")})`;
  const center = document.querySelector(".donut-center strong");
  if (center) center.textContent = money(total, currency);
}

function renderChart(items = []) {
  if (!items.length) return;
  const max = Math.max(1, ...items.flatMap(item => [
    Number(item.revenue || 0), Number(item.expenses || 0)
  ])) * 1.15;
  const x0 = 38, x1 = 633, y0 = 182, y1 = 19;
  const width = x1 - x0, height = y0 - y1;
  const points = items.map((item, index) => ({
    x: x0 + width * index / Math.max(1, items.length - 1),
    ry: y0 - Number(item.revenue || 0) / max * height,
    ey: y0 - Number(item.expenses || 0) / max * height
  }));
  const path = key => points.map((point, index) =>
    `${index ? "L" : "M"}${point.x.toFixed(1)} ${point[key].toFixed(1)}`
  ).join(" ");
  const revenuePath = path("ry");
  const expensePath = path("ey");
  document.getElementById("revenueLine")?.setAttribute("d", revenuePath);
  document.getElementById("expenseLine")?.setAttribute("d", expensePath);
  document.getElementById("revenueArea")?.setAttribute("d", `${revenuePath} L${x1} ${y0} L${x0} ${y0} Z`);

  const labels = [...document.querySelectorAll(".axis text")]
    .filter(element => Number(element.getAttribute("y")) > 190);
  labels.forEach((element, index) => {
    if (items[index]?.month) element.textContent = String(items[index].month).slice(0, 3).toUpperCase();
  });
}

function renderDashboard(data) {
  dashboardData = data;
  currentTransactions = data.recentTransactions || [];
  renderCompanies(data.companies || [], data.companyId);

  const name = data.firstName || "there";
  setText("userGreeting", name);
  setText("userAvatar", name.slice(0, 2).toUpperCase());

  const now = new Date();
  setText("currentPeriod", now.toLocaleDateString("uk-UA", { month: "long", year: "numeric" }).toUpperCase());
  setText("periodLabel", `◷  ${now.toLocaleDateString("uk-UA", { month: "short", day: "2-digit" })} — ${new Date(now.getFullYear(), now.getMonth() + 1, 0).toLocaleDateString("uk-UA", { month: "short", day: "2-digit", year: "numeric" })}`);

  const currency = data.currency || "USD";
  setText("totalRevenue", money(data.totalRevenue, currency));
  setText("totalExpenses", money(data.totalExpenses, currency));
  setText("netProfit", money(data.netProfit, currency));
  setText("profitMargin", `${Number(data.profitMargin || 0).toFixed(1)}%`);
  setText("revenueChange", changeText(data.revenueChangePercent));
  setText("expensesChange", changeText(data.expensesChangePercent));
  setText("profitChange", changeText(data.profitChangePercent));
  setText("marginChange", "Поточний показник");
  renderTransactions(data.recentTransactions || [], currency);
  renderBreakdown(data.expenseBreakdown || [], data.totalExpenses || 0, currency);
  renderChart(data.monthlyCashFlow || []);

  if (!data.companyId) {
    setText("aiInsight", "Створи компанію та додай перші транзакції, щоб побачити фінансову статистику.");
  } else {
    setText("aiInsight", `Дані компанії ${data.companyName}: дохід ${money(data.totalRevenue, currency)}, витрати ${money(data.totalExpenses, currency)}, чистий прибуток ${money(data.netProfit, currency)}.`);
  }
}

function demoDashboard(companyId = null) {
  const state = readDemoState();
  const companies = state.companies;
  const selected = companies.find(company => String(company.id) === String(companyId || state.selectedCompanyId)) || companies[0] || null;
  const transactions = selected
    ? state.transactions.filter(transaction => String(transaction.companyId) === String(selected.id))
    : [];
  const now = new Date();
  const thisMonth = transactions.filter(transaction => {
    const date = new Date(`${transaction.date}T00:00:00`);
    return date.getFullYear() === now.getFullYear() && date.getMonth() === now.getMonth();
  });
  const revenue = thisMonth.filter(item => item.type === "INCOME").reduce((sum, item) => sum + Number(item.amount), 0);
  const expenses = thisMonth.filter(item => item.type === "EXPENSE").reduce((sum, item) => sum + Number(item.amount), 0);
  const currency = selected?.currency || "USD";
  const categories = {};
  thisMonth.filter(item => item.type === "EXPENSE").forEach(item => {
    const key = item.category || "Інше";
    categories[key] = (categories[key] || 0) + Number(item.amount);
  });
  const categoryItems = Object.entries(categories).map(([category, amount]) => ({
    category, amount, percent: expenses ? amount / expenses * 100 : 0
  }));
  const recent = [...transactions].sort((a, b) => b.date.localeCompare(a.date)).slice(0, 8);

  return {
    firstName: "Demo", companyId: selected?.id || null,
    companyName: selected?.name || "", currency,
    totalRevenue: revenue, totalExpenses: expenses, netProfit: revenue - expenses,
    profitMargin: revenue ? (revenue - expenses) / revenue * 100 : 0,
    revenueChangePercent: 0, expensesChangePercent: 0, profitChangePercent: 0,
    monthlyCashFlow: [], recentTransactions: recent.map(item => ({
      ...item, date: item.date, category: item.category
    })), expenseBreakdown: categoryItems, companies
  };
}

async function loadDashboard(companyId = null) {
  if (isDemoMode()) {
    const state = readDemoState();
    if (companyId) {
      state.selectedCompanyId = companyId;
      writeDemoState(state);
    }
    renderDashboard(demoDashboard(companyId));
    updateAccountButton();
    return;
  }

  const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : "";
  try {
    const data = await api(`/api/dashboard${query}`, { method: "GET" });
    renderDashboard(data);
    updateAccountButton(data.firstName);
  } catch (error) {
    toast(error.message);
    if (error.message.includes("Сесія")) {
        localStorage.removeItem(TOKEN_KEY);
        updateAccountButton();
        renderDashboard(demoDashboard());
    }
  }
}

function showModal(title, bodyHtml, submitHandler = null, submitLabel = "Зберегти") {
  document.getElementById("afModalBackdrop")?.remove();
  const backdrop = document.createElement("div");
  backdrop.id = "afModalBackdrop";
  backdrop.className = "af-modal-backdrop";
  backdrop.innerHTML = `<section class="af-modal" role="dialog" aria-modal="true">
    <div class="af-modal-head"><h2>${escapeHtml(title)}</h2><button class="af-close" type="button" aria-label="Закрити">×</button></div>
    ${bodyHtml}
  </section>`;
  document.body.appendChild(backdrop);
  backdrop.querySelector(".af-close").addEventListener("click", () => backdrop.remove());
  backdrop.addEventListener("click", event => { if (event.target === backdrop) backdrop.remove(); });
  const form = backdrop.querySelector("form");
  if (form && submitHandler) {
    form.addEventListener("submit", async event => {
      event.preventDefault();
      const submit = form.querySelector('[type="submit"]');
      const error = form.querySelector(".af-error");
      if (error) error.textContent = "";
      if (submit) { submit.disabled = true; submit.textContent = "Обробка…"; }
      try {
        await submitHandler(new FormData(form), form);
      } catch (exception) {
        if (error) error.textContent = exception.message || "Сталася помилка.";
        else toast(exception.message || "Сталася помилка.");
      } finally {
        if (submit && document.body.contains(submit)) {
          submit.disabled = false;
          submit.textContent = submitLabel;
        }
      }
    });
  }
  return backdrop;
}

function authModal(mode = "login") {
  const isRegister = mode === "register";
  const fields = isRegister ? `
    <div class="af-field"><label for="afFirstName">Ім’я</label><input id="afFirstName" name="firstName" required maxlength="80" autocomplete="given-name"></div>
    <div class="af-field"><label for="afLastName">Прізвище</label><input id="afLastName" name="lastName" required maxlength="80" autocomplete="family-name"></div>
    <div class="af-field full"><label for="afUsername">Ім’я користувача</label><input id="afUsername" name="username" required maxlength="80" autocomplete="username"></div>` : "";
  const content = `<form id="afAuthForm" class="af-form">
    ${fields}
    <div class="af-field full"><label for="afEmail">Email</label><input id="afEmail" name="email" type="email" required autocomplete="email"></div>
    <div class="af-field full"><label for="afPassword">Пароль ${isRegister ? "(щонайменше 12 символів)" : ""}</label><input id="afPassword" name="password" type="password" required minlength="${isRegister ? "12" : "1"}" autocomplete="${isRegister ? "new-password" : "current-password"}"></div>
    <div class="af-field full"><div class="af-error" aria-live="polite"></div></div>
    <div class="af-field full"><div class="af-help">${isRegister ? "Реєстрація створює обліковий запис у базі Analitik. Це не вхід через Google." : "Без входу можна користуватися локальним деморежимом. Для збереження даних у базі увійди до облікового запису."}</div></div>
    <div class="af-field full af-actions"><button type="button" class="af-btn" id="afSwitchAuth">${isRegister ? "У мене вже є акаунт" : "Створити акаунт"}</button><button class="af-btn primary" type="submit">${isRegister ? "Зареєструватися" : "Увійти"}</button></div>
  </form>`;

  const modal = showModal(isRegister ? "Створення акаунта" : "Вхід в Analitik", content, async data => {
    const email = String(data.get("email") || "").trim().toLowerCase();
    const password = String(data.get("password") || "");
    if (isRegister) {
      if (password.length < 12) throw new Error("Пароль має містити щонайменше 12 символів.");
      const registration = {
        username: String(data.get("username") || email).trim(),
        email,
        password,
        firstName: String(data.get("firstName") || "").trim(),
        lastName: String(data.get("lastName") || "").trim()
      };
      await api("/api/auth/register", { method: "POST", body: JSON.stringify(registration) });
    }

    const result = await api("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password })
    });
    if (!result?.token) throw new Error("Сервер не повернув токен авторизації.");
    localStorage.setItem(TOKEN_KEY, result.token);
    modal.remove();
    await loadDashboard();
    if (currentPage !== "Overview") go(currentPage);
  }, isRegister ? "Зареєструватися" : "Увійти");

  modal.querySelector("#afSwitchAuth").addEventListener("click", () => authModal(isRegister ? "login" : "register"));
}

function updateAccountButton(firstName = "") {
  const button = document.getElementById("afAccountButton");
  if (!button) return;
  if (token()) {
    button.textContent = firstName ? `${firstName} · Вийти` : "Вийти";
    button.title = "Вийти з облікового запису";
    button.onclick = logout;
  } else {
    button.textContent = "Увійти / Реєстрація";
    button.title = "Увійти або створити акаунт";
    button.onclick = () => authModal("login");
  }
}

function logout() {
  localStorage.removeItem(TOKEN_KEY);
  currentPage = "Overview";
  document.getElementById("afPageView")?.remove();
  updateAccountButton();
  loadDashboard();
}

function openCompanyModal() {
  const content = `<form id="afCompanyForm" class="af-form">
    <div class="af-field full"><label>Назва компанії</label><input name="name" required maxlength="150" placeholder="Наприклад, Analitik LLC"></div>
    <div class="af-field full"><label>Опис</label><textarea name="description" maxlength="500" placeholder="Коротко про компанію"></textarea></div>
    <div class="af-field"><label>Галузь</label><input name="industry" required maxlength="100" placeholder="IT, торгівля, послуги"></div>
    <div class="af-field"><label>Країна</label><input name="country" required maxlength="100" value="Україна"></div>
    <div class="af-field"><label>Валюта</label><select name="currency"><option value="UAH">UAH — гривня</option><option value="USD">USD — долар</option><option value="EUR">EUR — євро</option></select></div>
    <div class="af-field"><label>Податковий номер</label><input name="taxNumber" ${isDemoMode() ? "" : "required"} maxlength="50" placeholder="ЄДРПОУ / Tax ID"></div>
    <div class="af-field full"><div class="af-help">${isDemoMode() ? "Демо: компанія зберігатиметься тільки в цьому браузері. Щоб записати її в базу даних, увійди в акаунт." : "Компанію буде створено в базі даних і прив’язано до твого акаунта."}</div></div>
    <div class="af-field full"><div class="af-error" aria-live="polite"></div></div>
    <div class="af-field full af-actions"><button type="button" class="af-btn" data-close>Скасувати</button><button type="submit" class="af-btn primary">Створити компанію</button></div>
  </form>`;
  const modal = showModal("Нова компанія", content, async data => {
    const company = {
      name: String(data.get("name") || "").trim(),
      description: String(data.get("description") || "").trim(),
      industry: String(data.get("industry") || "").trim(),
      country: String(data.get("country") || "").trim(),
      currency: String(data.get("currency") || "USD"),
      taxNumber: String(data.get("taxNumber") || "").trim()
    };
    if (!company.name || !company.industry || !company.country) throw new Error("Заповни назву, галузь і країну.");

    if (isDemoMode()) {
      const state = readDemoState();
      const record = { ...company, id: `demo-${Date.now()}` };
      state.companies.push(record);
      state.selectedCompanyId = record.id;
      writeDemoState(state);
    } else {
      if (!company.taxNumber) throw new Error("Для створення компанії в базі потрібен податковий номер.");
      await api("/api/companies", {
        method: "POST",
        body: JSON.stringify({ ...company, id: null, domain: "" })
      });
    }

    modal.remove();
    await loadDashboard(isDemoMode() ? readDemoState().selectedCompanyId : null);
    if (currentPage === "Companies") go("Companies");
  }, "Створити компанію");
  modal.querySelector("[data-close]").addEventListener("click", () => modal.remove());
}

async function openCategoryModal(companyId = selectedCompanyId()) {
  if (isDemoMode()) {
    toast("Створення категорій у базі доступне після входу.");
    return;
  }
  if (!companyId) {
    toast("Спочатку створи або обери компанію.");
    return;
  }
  const content = `<form id="afCategoryForm" class="af-form">
    <div class="af-field full"><label>Назва категорії</label><input name="name" required maxlength="100" placeholder="Наприклад, Оренда"></div>
    <div class="af-field"><label>Тип категорії</label><select name="type"><option value="RENT">Оренда</option><option value="SALARY">Зарплата</option><option value="MARKETING">Маркетинг</option></select></div>
    <div class="af-field"><label>Колір (необов’язково)</label><input name="color" maxlength="20" placeholder="#5DADE2"></div>
    <div class="af-field full"><label>Опис</label><input name="description" maxlength="255" placeholder="Короткий опис категорії"></div>
    <div class="af-field full"><div class="af-help">У поточній моделі Analitik доступні типи RENT, SALARY та MARKETING — по одному кожного типу на компанію.</div></div>
    <div class="af-field full"><div class="af-error" aria-live="polite"></div></div>
    <div class="af-field full af-actions"><button type="button" class="af-btn" data-close>Скасувати</button><button type="submit" class="af-btn primary">Створити категорію</button></div>
  </form>`;
  const modal = showModal("Нова категорія", content, async data => {
    const name = String(data.get("name") || "").trim();
    if (!name) throw new Error("Вкажи назву категорії.");
    await api(`/api/categories/company/${encodeURIComponent(companyId)}`, {
      method: "POST",
      body: JSON.stringify({
        name,
        type: String(data.get("type")),
        color: String(data.get("color") || "").trim() || null,
        description: String(data.get("description") || "").trim() || null
      })
    });
    modal.remove();
    if (currentPage === "Transactions") showTransactionsPage();
  }, "Створити категорію");
  modal.querySelector("[data-close]").addEventListener("click", () => modal.remove());
}

async function openTransactionModal() {
  const companies = isDemoMode() ? readDemoState().companies : (dashboardData?.companies || []);
  if (!companies.length) {
    toast("Спочатку створи компанію.");
    openCompanyModal();
    return;
  }
  const defaultCompany = selectedCompanyId() || companies[0].id;
  let categories = [];
  if (!isDemoMode()) {
    try {
      categories = await api(`/api/categories/company/${encodeURIComponent(defaultCompany)}`, { method: "GET" });
    } catch (error) {
      toast(`Не вдалося завантажити категорії: ${error.message}`);
      return;
    }
    if (!categories.length) {
      toast("У цієї компанії ще немає категорій. Спочатку створи категорію.");
      await openCategoryModal(defaultCompany);
      return;
    }
  }

  const categoryField = isDemoMode()
    ? `<div class="af-field"><label>Категорія</label><input name="category" maxlength="100" value="Інше" required></div>`
    : `<div class="af-field"><label>Категорія</label><select name="categoryId" required>${categories.map(category => `<option value="${escapeHtml(category.id)}">${escapeHtml(category.name)} · ${escapeHtml(category.type)}</option>`).join("")}</select></div>`;
  const content = `<form id="afTransactionForm" class="af-form">
    <div class="af-field"><label>Тип</label><select name="type"><option value="INCOME">Дохід</option><option value="EXPENSE">Витрата</option></select></div>
    <div class="af-field"><label>Сума</label><input name="amount" type="number" min="0.01" step="0.01" required placeholder="0.00"></div>
    <div class="af-field"><label>Валюта</label><select name="currency"><option value="UAH">UAH</option><option value="USD">USD</option><option value="EUR">EUR</option></select></div>
    <div class="af-field"><label>Дата</label><input name="date" type="date" required value="${new Date().toISOString().slice(0, 10)}"></div>
    <div class="af-field full"><label>Опис</label><input name="description" required maxlength="500" placeholder="За що отримано або сплачено кошти"></div>
    ${categoryField}
    <div class="af-field"><label>Компанія</label><select name="companyId">${companies.map(company => `<option value="${escapeHtml(company.id)}" ${String(company.id) === String(defaultCompany) ? "selected" : ""}>${escapeHtml(company.name)}</option>`).join("")}</select></div>
    <div class="af-field full"><div class="af-help">Транзакція буде збережена в базі даних вибраної компанії.</div></div>
    <div class="af-field full"><div class="af-error" aria-live="polite"></div></div>
    <div class="af-field full af-actions"><button type="button" class="af-btn" data-close>Скасувати</button><button type="submit" class="af-btn primary">Зберегти транзакцію</button></div>
  </form>`;
  const modal = showModal("Нова транзакція", content, async data => {
    const amount = Number(data.get("amount"));
    if (!Number.isFinite(amount) || amount <= 0) throw new Error("Сума має бути більшою за нуль.");
    const date = String(data.get("date"));
    const companyId = data.get("companyId");
    const type = String(data.get("type"));
    const description = String(data.get("description") || "").trim();
    const currency = String(data.get("currency"));

    if (isDemoMode()) {
      const state = readDemoState();
      state.transactions.push({
        id: `demo-tx-${Date.now()}`, companyId, amount, date, type,
        description, currency, category: String(data.get("category") || "Інше")
      });
      state.selectedCompanyId = companyId;
      writeDemoState(state);
    } else {
      const categoryId = Number(data.get("categoryId"));
      if (!Number.isInteger(categoryId) || categoryId <= 0) throw new Error("Обери категорію.");
      await api("/api/transactions", {
        method: "POST",
        body: JSON.stringify({
          amount, currency, type, description,
          transactionDate: date, categoryId,
          companyId: Number(companyId), startDate: date, endDate: date
        })
      });
    }

    modal.remove();
    await loadDashboard(companyId);
    if (currentPage === "Transactions") go("Transactions");
  }, "Зберегти транзакцію");

  const companySelect = modal.querySelector('select[name="companyId"]');
  const categorySelect = modal.querySelector('select[name="categoryId"]');
  if (companySelect && categorySelect) {
    companySelect.addEventListener("change", async () => {
      categorySelect.disabled = true;
      try {
        const nextCategories = await api(`/api/categories/company/${encodeURIComponent(companySelect.value)}`, { method: "GET" });
        categorySelect.innerHTML = nextCategories.map(category => `<option value="${escapeHtml(category.id)}">${escapeHtml(category.name)} · ${escapeHtml(category.type)}</option>`).join("");
        categorySelect.disabled = nextCategories.length === 0;
        if (!nextCategories.length) toast("Для цієї компанії спочатку створи категорію.");
      } catch (error) {
        categorySelect.innerHTML = "";
        toast(`Не вдалося завантажити категорії: ${error.message}`);
      }
    });
  }
  modal.querySelector("[data-close]").addEventListener("click", () => modal.remove());
}

function ensurePageView() {
  let view = document.getElementById("afPageView");
  if (!view) {
    view = document.createElement("div");
    view.id = "afPageView";
    view.className = "af-page-view";
    document.body.appendChild(view);
  }
  return view;
}

function pageFrame(title, description, content, action = "") {
  return `<main class="af-page">
    <div class="af-page-head"><div><h2>${escapeHtml(title)}</h2><p>${escapeHtml(description)}</p></div><div class="af-head-actions"><button class="af-btn" type="button" data-page="Overview">← Dashboard</button>${action}</div></div>
    ${content}
  </main>`;
}

async function showTransactionsPage() {
  const companyId = selectedCompanyId();
  const view = ensurePageView();
  const actions = `${isDemoMode() ? "" : '<button class="af-btn" id="afAddCategory">＋ Категорія</button>'}<button class="af-btn primary" id="afAddTx">＋ Додати транзакцію</button>`;
  view.innerHTML = pageFrame("Транзакції", "Перегляд і додавання доходів та витрат.", '<div class="af-page-card"><div class="af-empty">Завантаження транзакцій…</div></div>', actions);
  view.querySelector("#afAddTx").onclick = openTransactionModal;
  view.querySelector("#afAddCategory")?.addEventListener("click", () => openCategoryModal(companyId));
  if (!companyId) {
    view.querySelector(".af-empty").textContent = "Спочатку створи компанію.";
    return;
  }

  try {
    let transactions;
    if (isDemoMode()) {
      transactions = readDemoState().transactions.filter(item => String(item.companyId) === String(companyId));
    } else {
      transactions = await api(`/api/transactions/company/${encodeURIComponent(companyId)}`, { method: "GET" });
    }
    currentTransactions = transactions || [];
    const currency = dashboardData?.currency || "USD";
    const rows = currentTransactions.length ? currentTransactions.map(item => `
      <tr><td>${escapeHtml(item.description || "Транзакція")}</td>
      <td>${escapeHtml(item.category || item.categoryName || "—")}</td>
      <td>${escapeHtml(item.date || item.transactionDate || "—")}</td>
      <td>${escapeHtml(item.type === "INCOME" ? "Дохід" : "Витрата")}</td>
      <td>${escapeHtml(money(item.amount, item.currency || currency))}</td></tr>`).join("") : '<tr><td colspan="5" class="af-empty">Транзакцій поки немає.</td></tr>';
    view.querySelector(".af-page-card").innerHTML = `<div class="af-scroll"><table class="af-table"><thead><tr><th>Опис</th><th>Категорія</th><th>Дата</th><th>Тип</th><th>Сума</th></tr></thead><tbody>${rows}</tbody></table></div>`;
  } catch (error) {
    view.querySelector(".af-page-card").innerHTML = `<div class="af-empty">${escapeHtml(error.message)}</div>`;
  }
}

async function showCompaniesPage() {
  const view = ensurePageView();
  view.innerHTML = pageFrame("Компанії", "Керування компаніями, підключеними до Analitik.", '<div class="af-page-card"><div class="af-empty">Завантаження…</div></div>', '<button class="af-btn primary" id="afAddCompany">＋ Створити компанію</button>');
  view.querySelector("#afAddCompany").onclick = openCompanyModal;

  try {
    let companies;
    if (isDemoMode()) companies = readDemoState().companies;
    else companies = dashboardData?.companies || await api("/api/companies/my", { method: "GET" });
    view.querySelector(".af-page-card").innerHTML = companies.length
      ? `<div class="af-grid">${companies.map(company => `<article class="af-page-card af-flush"><strong>${escapeHtml(company.name)}</strong><p class="af-help">${escapeHtml(company.industry || "")}</p><p class="af-help">${escapeHtml(company.country || "")} · ${escapeHtml(company.currency || "USD")}</p><button class="af-btn" data-select-company="${escapeHtml(company.id)}">Відкрити Dashboard</button></article>`).join("")}</div>`
      : '<div class="af-empty">Компаній ще немає. Натисни «Створити компанію».</div>';
    view.querySelectorAll("[data-select-company]").forEach(button => {
      button.onclick = async () => {
        const id = button.dataset.selectCompany;
        if (isDemoMode()) {
          const state = readDemoState(); state.selectedCompanyId = id; writeDemoState(state);
        }
        await loadDashboard(id);
        go("Overview");
      };
    });
  } catch (error) {
    view.querySelector(".af-page-card").innerHTML = `<div class="af-empty">${escapeHtml(error.message)}</div>`;
  }
}

function showReportsPage() {
  const view = ensurePageView();
  const companyId = selectedCompanyId();
  const content = `<section class="af-page-card">
    ${isDemoMode() ? '<div class="af-note">У деморежимі звіти не надсилаються на сервер. Увійди до акаунта, щоб отримати звіт із бази даних.</div>' : ""}
    <form id="afReportForm" class="af-form">
      <div class="af-field"><label>Початок періоду</label><input type="date" name="start" required value="${new Date(new Date().getFullYear(), new Date().getMonth(), 1).toISOString().slice(0, 10)}"></div>
      <div class="af-field"><label>Кінець періоду</label><input type="date" name="end" required value="${new Date().toISOString().slice(0, 10)}"></div>
      <div class="af-field full"><div class="af-error" aria-live="polite"></div><div class="af-actions"><button type="submit" class="af-btn primary" ${isDemoMode() || !companyId ? "disabled" : ""}>Створити звіт</button><button type="button" class="af-btn" id="afCompareReport" ${isDemoMode() || !companyId ? "disabled" : ""}>Порівняти з попереднім періодом</button></div></div>
    </form>
  </section><section class="af-page-card" id="afReportResult"><div class="af-empty">Обери період і створи звіт.</div></section>`;
  view.innerHTML = pageFrame("Фінансові звіти", "Підсумки за вибраний період та порівняння періодів.", content);

  async function submitReport(comparison) {
    const form = view.querySelector("#afReportForm");
    const data = new FormData(form);
    const start = String(data.get("start"));
    const end = String(data.get("end"));
    const error = form.querySelector(".af-error");
    error.textContent = "";
    if (start > end) { error.textContent = "Початок періоду не може бути пізніше за кінець."; return; }
    const endpoint = `/api/reports/${encodeURIComponent(companyId)}${comparison ? "/comparison" : ""}`;
    const request = { createdAt: `${start}T00:00:00`, endDate: `${end}T23:59:59` };
    try {
      const result = await api(endpoint, { method: "POST", body: JSON.stringify(request) });
      const reports = Array.isArray(result) ? result : [result];
      view.querySelector("#afReportResult").innerHTML = reports.map((report, index) => `
        <h3 class="af-h3">${comparison ? (index === 0 ? "Попередній період" : "Обраний період") : "Результат звіту"}</h3>
        <div class="af-grid">
          <div><div class="af-help">Доходи</div><strong>${escapeHtml(money(report.totalIncome, dashboardData?.currency))}</strong></div>
          <div><div class="af-help">Витрати</div><strong>${escapeHtml(money(report.totalExpenses, dashboardData?.currency))}</strong></div>
          <div><div class="af-help">Чистий прибуток</div><strong>${escapeHtml(money(report.netProfit, dashboardData?.currency))}</strong></div>
          <div><div class="af-help">Кількість транзакцій</div><strong>${escapeHtml(report.transactionCount ?? 0)}</strong></div>
          <div><div class="af-help">Рентабельність</div><strong>${escapeHtml(Number(report.profitMargin || 0).toFixed(2))}%</strong></div>
        </div>`).join("<hr class='af-divider'>");
    } catch (exception) { error.textContent = exception.message; }
  }
  view.querySelector("#afReportForm").addEventListener("submit", event => { event.preventDefault(); submitReport(false); });
  view.querySelector("#afCompareReport").addEventListener("click", () => submitReport(true));
}

function chatTypeFor(kind) {
  return kind === "assistant" ? "ASSISTANT" : "AGENT";
}

function chatGreeting(kind) {
  return kind === "assistant"
    ? "Привіт! Я AI-помічник Analitik. Допоможу пояснити фінансові показники та відповісти на запитання."
    : "Привіт! Я AI-агент Analitik. Можу аналізувати дані компанії та використовувати фінансові інструменти.";
}

function chatTime(value) {
  const date = value ? new Date(value) : new Date();
  return Number.isNaN(date.getTime())
    ? ""
    : date.toLocaleTimeString("uk-UA", { hour: "2-digit", minute: "2-digit" });
}

function normalizeChatMessage(item) {
  const role = String(item?.role || "assistant").toLowerCase();
  return {
    role: role === "user" ? "user" : "assistant",
    content: String(item?.content || ""),
    time: item?.createdAt || item?.time || new Date().toISOString()
  };
}

function chatMessageMarkup(item) {
  const isUser = item.role === "user";
  return `<div class="af-chat-row ${isUser ? "user" : "assistant"}">
    <div class="af-chat-avatar">${isUser ? "В" : "✦"}</div>
    <div><div class="af-chat-message">${escapeHtml(item.content || "")}</div><span class="af-chat-meta">${isUser ? "Ти" : "Analitik AI"} · ${escapeHtml(chatTime(item.time))}</span></div>
  </div>`;
}

function renderChatHistory(kind, log) {
  const state = aiChatState[kind];
  if (!state.history.length) {
    log.innerHTML = `<div class="af-chat-empty">${escapeHtml(chatGreeting(kind))}<br><span class="af-muted">Напиши повідомлення нижче, щоб почати розмову.</span></div>`;
    return;
  }
  log.innerHTML = state.history.map(chatMessageMarkup).join("");
  log.scrollTop = log.scrollHeight;
}

function setChatStatus(view, message, isError = false) {
  const status = view?.querySelector("#afChatStatus");
  if (!status) return;
  status.textContent = message;
  status.style.color = isError ? "#ffbac3" : "#a9c4d3";
}

function renderConversationSelect(kind, view) {
  const state = aiChatState[kind];
  const select = view.querySelector("#afChatHistorySelect");
  if (!select) return;
  const options = state.conversations.map(id => {
    const shortId = String(id).split(":").slice(-1)[0].slice(0, 8);
    return `<option value="${escapeHtml(id)}" ${id === state.conversationId ? "selected" : ""}>Діалог ${escapeHtml(shortId)}</option>`;
  }).join("");
  select.innerHTML = `<option value="">${state.conversationId ? "Поточний діалог" : "Новий діалог"}</option>${options}`;
  select.value = state.conversationId || "";
}

async function refreshConversationList(kind, view) {
  const state = aiChatState[kind];
  const companyId = selectedCompanyId();
  if (isDemoMode() || !companyId) {
    state.conversations = [];
    renderConversationSelect(kind, view);
    return;
  }

  const query = `?companyId=${encodeURIComponent(companyId)}&chatType=${encodeURIComponent(chatTypeFor(kind))}`;
  const result = await api(`${AI_CONVERSATIONS_API}${query}`, { method: "GET" });
  state.conversations = Array.isArray(result) ? result : [];
  renderConversationSelect(kind, view);
}

async function loadServerConversation(kind, conversationId, view) {
  const state = aiChatState[kind];
  if (!conversationId) {
    state.conversationId = null;
    state.history = [];
    renderConversationSelect(kind, view);
    renderChatHistory(kind, view.querySelector("#afChatLog"));
    return;
  }

  setChatStatus(view, "Завантаження історії…");
  const messages = await api(`${AI_CONVERSATIONS_API}/${encodeURIComponent(conversationId)}`, { method: "GET" });
  state.conversationId = conversationId;
  state.history = (Array.isArray(messages) ? messages : []).map(normalizeChatMessage);
  renderConversationSelect(kind, view);
  renderChatHistory(kind, view.querySelector("#afChatLog"));
  setChatStatus(view, `Історію завантажено · ${state.history.length} повідомлень`);
}

async function initializeChatWorkspace(kind, view) {
  const state = aiChatState[kind];
  if (isDemoMode()) {
    setChatStatus(view, "Демо-режим · для AI потрібен вхід");
    view.querySelector("#afChatForm [type=submit]").disabled = true;
    setChatStatus(view, "Увійди або зареєструйся, щоб користуватися AI-чатом.", true);
    return;
  }

  if (!selectedCompanyId()) {
    setChatStatus(view, "Спочатку створи або обери компанію.", true);
    view.querySelector("#afChatForm [type=submit]").disabled = true;
    return;
  }

  try {
    await refreshConversationList(kind, view);
    const firstConversation = state.conversations[0] || null;
    await loadServerConversation(kind, firstConversation, view);
    if (!firstConversation) setChatStatus(view, "Готово · новий діалог");
  } catch (error) {
    // The chat can still be submitted; the response may create and return a new conversation ID.
    setChatStatus(view, `Не вдалося завантажити список історії: ${error.message}`, true);
  }
}

async function startNewChat(kind, view) {
  const state = aiChatState[kind];
  state.conversationId = null;
  state.history = [];
  renderConversationSelect(kind, view);
  renderChatHistory(kind, view.querySelector("#afChatLog"));
  setChatStatus(view, "Новий діалог · повідомлення буде збережено на сервері");
  view.querySelector('textarea[name="message"]')?.focus();
}

async function deleteCurrentChat(kind, view) {
  const state = aiChatState[kind];
  if (!state.conversationId) {
    await startNewChat(kind, view);
    return;
  }
  if (!window.confirm("Видалити цей діалог разом з історією з бази даних?")) return;
  try {
    await api(`${AI_CONVERSATIONS_API}/${encodeURIComponent(state.conversationId)}`, { method: "DELETE" });
    state.conversationId = null;
    state.history = [];
    await refreshConversationList(kind, view);
    renderChatHistory(kind, view.querySelector("#afChatLog"));
    setChatStatus(view, "Діалог видалено.");
  } catch (error) {
    setChatStatus(view, `Не вдалося видалити діалог: ${error.message}`, true);
  }
}

function chatPageShell(kind, title, description, statusText, suggestions, extraControls = "") {
  const state = aiChatState[kind];
  const note = isDemoMode()
    ? '<p class="af-help">Щоб користуватися AI-чатами, увійди та обери компанію.</p>'
    : '';
  const view = ensurePageView();
  const content = `${note}<section class="af-page-card">
    <div class="af-chat-toolbar">
      <span class="af-chat-status" id="afChatStatus">${escapeHtml(statusText)}</span>
      <div class="af-toolbar-actions">
        ${extraControls}
        <select id="afChatHistorySelect" aria-label="Історія діалогів"><option value="">Новий діалог</option></select>
        <button class="af-btn" type="button" id="afNewChat">＋ Новий чат</button>
        <button class="af-btn" type="button" id="afDeleteChat">Видалити діалог</button>
      </div>
    </div>
    <div class="af-chat-shell">
      <div class="af-chat-main">
        <div id="afChatLog" class="af-chat-log" aria-live="polite"></div>
        <form id="afChatForm" class="af-chat-composer">
          <textarea name="message" required maxlength="6000" placeholder="Напиши повідомлення…" aria-label="Твоє повідомлення"></textarea>
          <button class="af-btn primary" type="submit" ${isDemoMode() ? "disabled" : ""}>Надіслати ↑</button>
        </form>
        <div class="af-help">Відповіді AI можуть потребувати перевірки. Фінансові рішення перевіряй за даними обліку.</div>
      </div>
      <aside class="af-chat-side"><h3>Приклади запитань</h3>${suggestions.map((item, index) => `<button type="button" class="af-chat-suggestion" data-suggestion="${index}">${escapeHtml(item)}</button>`).join("")}</aside>
    </div>
  </section>`;
  view.innerHTML = pageFrame(title, description, content);
  renderConversationSelect(kind, view);
  renderChatHistory(kind, view.querySelector("#afChatLog"));

  view.querySelector("#afNewChat").addEventListener("click", () => startNewChat(kind, view));
  view.querySelector("#afDeleteChat").addEventListener("click", () => deleteCurrentChat(kind, view));
  view.querySelector("#afChatHistorySelect").addEventListener("change", async event => {
    try {
      await loadServerConversation(kind, event.target.value || null, view);
    } catch (error) {
      setChatStatus(view, `Не вдалося відкрити діалог: ${error.message}`, true);
    }
  });
  view.querySelectorAll("[data-suggestion]").forEach(button => {
    button.addEventListener("click", () => {
      const textarea = view.querySelector('textarea[name="message"]');
      textarea.value = suggestions[Number(button.dataset.suggestion)] || "";
      textarea.focus();
    });
  });

  initializeChatWorkspace(kind, view);
  return view;
}

function localIsoDate(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function appendChatMessage(kind, role, content) {
  const state = aiChatState[kind];
  state.history.push({ role, content: String(content || ""), time: new Date().toISOString() });
  const log = document.getElementById("afChatLog");
  if (log) renderChatHistory(kind, log);
}

async function submitChatMessage(kind, view, event) {
  event.preventDefault();
  const state = aiChatState[kind];
  const form = event.currentTarget;
  const textarea = form.querySelector('textarea[name="message"]');
  const message = textarea.value.trim();
  const companyId = selectedCompanyId();
  if (!message || state.busy) return;

  if (isDemoMode()) {
    setChatStatus(view, "Для використання AI увійди або зареєструйся.", true);
    return;
  }
  if (!companyId) {
    setChatStatus(view, "Спочатку створи або обери компанію.", true);
    return;
  }

  state.busy = true;
  const submit = form.querySelector('[type="submit"]');
  submit.disabled = true;
  submit.textContent = kind === "assistant" ? "Помічник думає…" : "Агент працює…";
  textarea.value = "";
  appendChatMessage(kind, "user", message);
  setChatStatus(view, "Повідомлення надіслано · очікування відповіді…");

  try {
    let response;
    if (kind === "assistant") {
      const today = new Date();
      const start = new Date(today.getFullYear(), today.getMonth(), 1);
      response = await api("/api/ai/assistant/chat", {
        method: "POST",
        body: JSON.stringify({
          companyId: Number(companyId),
          question: message,
          conversationId: state.conversationId,
          startDate: localIsoDate(start),
          endDate: localIsoDate(today)
        })
      });
    } else {
      const mode = view.querySelector("#afAgentMode")?.value || "FAST";
      response = await api("/api/agent/analyze", {
        method: "POST",
        body: JSON.stringify({
          message,
          mode,
          companyId: Number(companyId),
          conversationId: state.conversationId
        })
      });
    }

    if (response?.conversationId) state.conversationId = response.conversationId;
    const answer = response?.answer || response?.response || response?.message || "Сервер повернув порожню відповідь.";
    appendChatMessage(kind, "assistant", answer);
    try {
      await refreshConversationList(kind, view);
      renderConversationSelect(kind, view);
    } catch (_) {
      // The message has already been saved with the AI response on the server.
    }
    setChatStatus(view, "Відповідь отримано · історію збережено на сервері");
  } catch (error) {
    appendChatMessage(kind, "assistant", `Помилка: ${error.message}`);
    setChatStatus(view, `Не вдалося отримати відповідь: ${error.message}`, true);
  } finally {
    state.busy = false;
    submit.disabled = false;
    submit.textContent = "Надіслати ↑";
    textarea.focus();
  }
}

function showAiAssistantPage() {
  const view = chatPageShell(
    "assistant",
    "AI-помічник",
    "Фінансові запитання, пояснення показників і практичні поради.",
    "AI Assistant · фінансові запитання та пояснення",
    [
      "Поясни різницю між доходом і чистим прибутком.",
      "Поясни мої доходи та витрати за цей місяць.",
      "Які фінансові показники варто відстежувати щомісяця?"
    ]
  );
  view.querySelector("#afChatForm").addEventListener("submit", event => submitChatMessage("assistant", view, event));
}

function showAiAgentPage() {
  const modeControl = '<label class="af-chat-status af-model">Модель <select id="afAgentMode"><option value="FAST">FAST · Gemini</option><option value="SMART">SMART · OpenAI</option></select></label>';
  const view = chatPageShell(
    "agent",
    "AI-агент",
    "AI-агент із доступом до фінансових інструментів та поглибленого аналізу.",
    "AI Agent · FAST — Gemini · SMART — OpenAI",
    [
      "Проаналізуй прибутковість моєї компанії.",
      "Знайди основні фінансові ризики.",
      "Проаналізуй витрати та запропонуй способи оптимізації."
    ],
    modeControl
  );
  view.querySelector("#afChatForm").addEventListener("submit", event => submitChatMessage("agent", view, event));
}

function showDataSourcesPage() {
  const view = ensurePageView();
  const accessMessage = isDemoMode()
    ? '<p class="af-help">Для імпорту потрібен вхід і вибрана компанія.</p>'
    : '<p class="af-help">Підтримуються CSV, Excel (.xlsx, .xls) та текстові PDF із табличними рядками. Дані після перевірки імпортуються як транзакції вибраної компанії.</p>';

  view.innerHTML = pageFrame("Джерела даних", "Імпорт фінансових операцій у PostgreSQL.", `<section class="af-page-card">
    ${accessMessage}
    <div class="af-field"><label for="afImportFile">Фінансовий файл</label><input id="afImportFile" type="file" accept=".csv,.xlsx,.xls,.pdf,text/csv,application/pdf,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet,application/vnd.ms-excel" ${isDemoMode() ? "disabled" : ""}></div>
    <div class="af-actions af-mt14"><button class="af-btn primary" id="afImportButton" type="button" ${isDemoMode() ? "disabled" : ""}>Перевірити та імпортувати</button></div>
    <div id="afImportStatus" class="af-help" role="status" aria-live="polite">Файл не вибрано.</div>
    <div id="afCsvPreview"></div>
  </section>`);

  const fileInput = view.querySelector("#afImportFile");
  const importButton = view.querySelector("#afImportButton");
  const status = view.querySelector("#afImportStatus");
  const preview = view.querySelector("#afCsvPreview");

  fileInput?.addEventListener("change", async event => {
    const file = event.target.files?.[0];
    preview.innerHTML = "";
    if (!file) {
      status.textContent = "Файл не вибрано.";
      return;
    }
    status.textContent = `${file.name} · ${(file.size / 1024 / 1024).toFixed(2)} MB`;
    if (file.name.toLowerCase().endsWith(".csv")) {
      try {
        const text = await file.text();
        const lines = text.split(/\r?\n/).filter(Boolean).slice(0, 8);
        const rows = lines.map(line => line.split(/,(?=(?:[^"]*"[^"]*")*[^"]*$)/).map(cell => cell.replace(/^"|"$/g, "")));
        preview.innerHTML = `<div class="af-scroll"><table class="af-table"><tbody>${rows.map(row => `<tr>${row.map(cell => `<td>${escapeHtml(cell)}</td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
      } catch (_) {
        status.textContent = "Не вдалося прочитати попередній перегляд CSV. Файл усе ще можна імпортувати.";
      }
    }
  });

  importButton?.addEventListener("click", async () => {
    const file = fileInput?.files?.[0];
    const companyId = selectedCompanyId();
    if (!file) {
      status.textContent = "Спочатку обери файл.";
      return;
    }
    if (!companyId) {
      status.textContent = "Спочатку створи або обери компанію.";
      return;
    }
    const formData = new FormData();
    formData.append("file", file);
    importButton.disabled = true;
    importButton.textContent = "Імпорт триває…";
    status.textContent = "Файл передається на сервер і проходить ETL-перевірку…";
    try {
      const result = await api(`/api/data/import?companyId=${encodeURIComponent(companyId)}`, {
        method: "POST",
        body: formData
      });
      status.textContent = `Перевірено записів: ${result.extractedRecords}. Імпортовано: ${result.loadedRecords}. Пропущено дублікатів: ${result.skippedRecords}. Не імпортовано: ${result.failedRecords}.`;
      if (result.failedRecords > 0) {
        const note = document.createElement("p");
        note.textContent = "Частину записів не вдалося імпортувати. Перевір формат файлу та обов’язкові поля.";
        status.appendChild(note);
      }
      if (result.loadedRecords > 0) {
        await loadDashboard();
      }
    } catch (error) {
      status.textContent = `Імпорт не виконано: ${error.message}`;
    } finally {
      importButton.disabled = false;
      importButton.textContent = "Перевірити та імпортувати";
    }
  });
}

function showSettingsPage() {
  const view = ensurePageView();
  const content = isDemoMode()
    ? '<section class="af-page-card"><div class="af-note">Налаштування облікового запису доступні після входу. У деморежимі компанії та транзакції зберігаються тільки в локальному сховищі браузера.</div><button class="af-btn primary" id="afSignInFromSettings">Увійти або зареєструватися</button></section>'
    : `<section class="af-page-card"><h3 class="af-h3 af-mt0">Зміна пароля</h3><form id="afPasswordForm" class="af-form">
      <div class="af-field full"><label>Поточний пароль</label><input name="oldPassword" type="password" required autocomplete="current-password"></div>
      <div class="af-field"><label>Новий пароль (мін. 12 символів)</label><input name="newPassword" type="password" minlength="12" required autocomplete="new-password"></div>
      <div class="af-field"><label>Підтвердити новий пароль</label><input name="confirmPassword" type="password" minlength="12" required autocomplete="new-password"></div>
      <div class="af-field full"><div class="af-error"></div><div class="af-actions"><button class="af-btn primary" type="submit">Змінити пароль</button></div></div>
    </form></section>`;
  view.innerHTML = pageFrame("Налаштування", "Керування обліковим записом Analitik.", content);
  view.querySelector("#afSignInFromSettings")?.addEventListener("click", () => authModal("login"));
  view.querySelector("#afPasswordForm")?.addEventListener("submit", async event => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const newPassword = String(data.get("newPassword"));
    if (newPassword !== String(data.get("confirmPassword"))) {
      form.querySelector(".af-error").textContent = "Нові паролі не збігаються.";
      return;
    }
    try {
      await api("/api/auth/change-password", {
        method: "PUT",
        body: JSON.stringify({
          oldPassword: data.get("oldPassword"),
          newPassword,
          confirmPassword: data.get("confirmPassword")
        })
      });
      form.reset();
      form.querySelector(".af-error").textContent = "";
    } catch (error) { form.querySelector(".af-error").textContent = error.message; }
  });
}

function go(page, element = null) {
  currentPage = page;
  document.querySelectorAll(".nav button").forEach(button => button.classList.remove("active"));
  const activeButton = element || [...document.querySelectorAll(".nav button")]
    .find(button => button.dataset.analitikPage === page || button.title === page);
  if (activeButton) activeButton.classList.add("active");

  if (page === "Overview") {
    document.getElementById("afPageView")?.remove();
    window.scrollTo({ top: 0, behavior: "smooth" });
    return;
  }

  if (page === "Transactions") showTransactionsPage();
  else if (page === "Companies") showCompaniesPage();
  else if (page === "Reports") showReportsPage();
  else if (page === "AI Assistant") showAiAssistantPage();
  else if (page === "AI Agent" || page === "AI Analyst") showAiAgentPage();
  else if (page === "Data sources") showDataSourcesPage();
  else if (page === "Settings") showSettingsPage();
  else {
    const view = ensurePageView();
    view.innerHTML = pageFrame(page, "Розділ Analitik", `<section class="af-page-card"><div class="af-empty">Для цього розділу ще немає Backend-функціональності.</div></section>`);
  }
}

function ensureAiNavigation() {
  const nav = document.querySelector(".nav");
  if (!nav) return;

  let assistantButton = nav.querySelector('[data-analitik-page="AI Assistant"]');
  let legacyButton = nav.querySelector('button[title="AI Analyst"]');
  if (!assistantButton && legacyButton) {
    assistantButton = legacyButton;
    assistantButton.removeAttribute("onclick");
    assistantButton.dataset.analitikPage = "AI Assistant";
    assistantButton.title = "AI Assistant";
    assistantButton.setAttribute("aria-label", "AI Assistant");
    assistantButton.textContent = "✦";
    assistantButton.addEventListener("click", () => go("AI Assistant", assistantButton));
  }

  if (!assistantButton) {
    assistantButton = document.createElement("button");
    assistantButton.type = "button";
    assistantButton.dataset.analitikPage = "AI Assistant";
    assistantButton.title = "AI Assistant";
    assistantButton.textContent = "✦";
    assistantButton.addEventListener("click", () => go("AI Assistant", assistantButton));
    nav.appendChild(assistantButton);
  }

  let agentButton = nav.querySelector('[data-analitik-page="AI Agent"]');
  if (!agentButton) {
    agentButton = document.createElement("button");
    agentButton.type = "button";
    agentButton.dataset.analitikPage = "AI Agent";
    agentButton.title = "AI Agent";
    agentButton.setAttribute("aria-label", "AI Agent");
    agentButton.textContent = "⌘";
    agentButton.addEventListener("click", () => go("AI Agent", agentButton));
    assistantButton.insertAdjacentElement("afterend", agentButton);
  }
}

function bindExistingDashboardControls() {
  ensureAiNavigation();
  const accountArea = document.querySelector(".topright");
  if (accountArea && !document.getElementById("afAccountButton")) {
    const button = document.createElement("button");
    button.id = "afAccountButton";
    button.className = "af-account-button";
    accountArea.insertBefore(button, accountArea.querySelector(".avatar"));
  }
  updateAccountButton();

  const createCompany = document.createElement("button");
  createCompany.id = "afCreateCompanyQuick";
  createCompany.className = "select";
  createCompany.type = "button";
  createCompany.textContent = "+ Компанія";
  createCompany.style.marginLeft = "6px";
  const companySelect = document.getElementById("companySelect");
  if (companySelect && !document.getElementById("afCreateCompanyQuick")) {
    companySelect.insertAdjacentElement("afterend", createCompany);
    createCompany.addEventListener("click", openCompanyModal);
  }

  const accountButton = document.getElementById("afAccountButton");
  if (accountButton) accountButton.onclick = () => token() ? logout() : authModal("login");

  const companyPicker = document.getElementById("companySelect");
  if (companyPicker) companyPicker.addEventListener("change", event => {
    if (event.target.value) loadDashboard(event.target.value);
  });

  const search = document.getElementById("search");
  if (search) {
    search.onkeydown = event => {
      if (event.key !== "Enter") return;
      const term = search.value.trim().toLowerCase();
      if (!term) return;
      go("Transactions");
      setTimeout(() => {
        const page = document.getElementById("afPageView");
        if (!page) return;
        const rows = [...page.querySelectorAll("tbody tr")];
        let found = 0;
        rows.forEach(row => {
          const match = row.textContent.toLowerCase().includes(term);
          row.style.display = match ? "" : "none";
          if (match) found++;
        });
        toast(found ? `Знайдено записів: ${found}` : "Нічого не знайдено.");
      }, 250);
    };
  }
}

function bindCspSafeDashboardActions() {
  document.addEventListener("click", event => {
    const pageControl = event.target.closest("[data-page]");
    if (pageControl) {
      event.preventDefault();
      go(pageControl.dataset.page, pageControl.matches(".nav button") ? pageControl : null);
      return;
    }

    const toastControl = event.target.closest("[data-toast]");
    if (toastControl) {
      event.preventDefault();
      toast(toastControl.dataset.toast);
      return;
    }

    const actionControl = event.target.closest("[data-action]");
    if (!actionControl) return;

    event.preventDefault();
    if (actionControl.dataset.action === "logout") logout();
    else if (actionControl.dataset.action === "add-transaction") openTransactionModal();
    else if (actionControl.dataset.action === "help") {
      showModal("Довідка Analitik", '<p class="af-help">У деморежимі дані зберігаються в цьому браузері. Для роботи з базою даних зареєструйся або увійди. Для підтримки Backend API звернись до розробника проєкту.</p>');
    }
  });

  const periodSelect = document.getElementById("period");
  if (periodSelect) {
    periodSelect.addEventListener("change", () => {
      toast(`Showing ${periodSelect.value}`);
    });
  }
}

document.addEventListener("DOMContentLoaded", async () => {
  bindCspSafeDashboardActions();
  bindExistingDashboardControls();
  await loadDashboard();
  document.addEventListener("keydown", event => {
    if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
      event.preventDefault();
      document.getElementById("search")?.focus();
    }
    if (event.key === "Escape") document.getElementById("afModalBackdrop")?.remove();
  });
});

// PWA: реєстрація Service Worker
if ("serviceWorker" in navigator) {
    window.addEventListener("load", async () => {
        try {
            const registration = await navigator.serviceWorker.register(
                "/service-worker.js"
            );

            console.log(
                "Analitik PWA: Service Worker registered successfully",
                registration.scope
            );

        } catch (error) {
            console.error(
                "Analitik PWA: Service Worker registration failed",
                error
            );
        }
    });
}