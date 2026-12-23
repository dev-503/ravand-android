function cleanDigits(str) {
  if (str === null || str === undefined) return "";
  const fa = "۰۱۲۳۴۵۶۷۸۹";
  const ar = "٠١٢٣٤٥٦٧٨٩";
  return String(str)
    .replace(/[۰-۹]/g, (d) => String(fa.indexOf(d)))
    .replace(/[٠-٩]/g, (d) => String(ar.indexOf(d)))
    .replace(/\s+/g, "");
}

// رَوَند (Ravand) — فرانت‌اند دسکتاپ ویندوز (Tauri WebView)
// بازسازی دقیق رابط Next.js اصلی + ورود پرسنل با Google Authenticator (TOTP)

const invoke = async (name, args = {}) => {
  if (!window.__TAURI__?.core?.invoke) throw new Error("Tauri bridge آماده نیست");
  return window.__TAURI__.core.invoke(name, args);
};
const fa = (n, d = 1) =>
  new Intl.NumberFormat("fa-IR", { maximumFractionDigits: d }).format(n);
const nowFmt = () =>
  new Intl.DateTimeFormat("fa-IR", {
    weekday: "long",
    day: "numeric",
    month: "long",
  }).format(new Date());
const timeFmt = () =>
  new Intl.DateTimeFormat("fa-IR", { hour: "2-digit", minute: "2-digit" }).format(new Date());

const state = {
  dashboard: null,
  page: "پیشخوان",
  query: "",
  statusFilter: "همه",
  selectedMonth: "آبان ۱۴۰۵",
  loginMode: "admin",
  logged: false,
  role: "",
  employeeId: null,
  events: [],
  periods: [],
  loginErr: "",
  empForm: { u: "", p: "", t: "" },
  adminForm: { u: "", p: "" },
  settings: { theme: "mint", font: "arad", orgName: "نوآوران فردا", adminUser: "admin" },
  newPeriod: { title: "", starts: "", ends: "" },
  enroll: null, // {employeeId, qr_svg, secret, otpauth_uri, code}
};

let tick = setInterval(() => {
  if (state.logged) renderTopbarTime();
}, 30000);

/** اعمال فوری فونت روی <html> و <body> — مستقل از render چرخه */
function applyFont(font = "arad") {
  const isVazir = font === "vazirmatn";
  const fontFamily = isVazir
    ? '"Vazirmatn", -apple-system, BlinkMacSystemFont, "Segoe UI", Tahoma, sans-serif'
    : '"Arad", "Vazirmatn", -apple-system, BlinkMacSystemFont, "Segoe UI", Tahoma, sans-serif';
  document.documentElement.style.setProperty("--font-body", fontFamily);
  document.body.style.fontFamily = fontFamily;
}

function toast(msg) {
  const root = document.getElementById("toast-root");
  root.innerHTML = `<div class="toast">✓ ${msg}</div>`;
  setTimeout(() => (root.innerHTML = ""), 2600);
}

function notify(m) {
  toast(m);
}

async function load() {
  state.dashboard = await invoke("get_dashboard");
  state.settings = {
    theme: state.dashboard.settings.theme,
    font: state.dashboard.settings.font,
    orgName: state.dashboard.settings.org_name,
    adminUser: state.dashboard.settings.admin_username,
  };
  state.periods = await invoke("list_periods");
  // اعمال فوری فونت بدون نیاز به re-render
  applyFont(state.settings.font);
}

function esc(s) {
  return String(s ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

// ---------- ورود ----------
function loginView() {
  const root = document.getElementById("root");
  const isEmp = state.loginMode === "employee";
  root.innerHTML = `
  <main class="login-shell${state.settings.font === "arad" ? " font-arad" : ""}" dir="rtl">
    <div class="login-art">
      <div class="art-orbit orbit-one"></div>
      <div class="art-orbit orbit-two"></div>
      <div class="art-chip">◉ حضور و غیاب هوشمند</div>
      <div class="art-copy">
        <div class="art-mark">ر</div>
        <h1>وقت ارزشمندترین<br/>دارایی شماست.</h1>
        <p>مدیریت دقیق زمان، شروع یک تیم هماهنگ و موفق است.</p>
        <div class="art-foot"><span>● ● ●</span><span>تجربه‌ای روان، برای یک روز کاری بهتر</span></div>
      </div>
    </div>
    <div class="login-panel">
      <div class="login-top"><span class="brand-icon">ر</span><span>رَوَند <small>سامانه حضور و غیاب · Ravand</small></span></div>
      <div class="login-box">
        <div class="login-caption">${isEmp ? "ورود پرسنل با Authenticator" : "خوش برگشتی 👋"}</div>
        <h2>${isEmp ? "ورود کارکنان" : "ورود به پنل مدیریت"}</h2>
        <p>${isEmp ? "ورود سریع و امن تنها با شناسه پرسنلی و کد ۶ رقمی Google Authenticator" : "برای ادامه، اطلاعات حساب خود را وارد کنید."}</p>
        <div class="flow-tabs">
          <button class="${!isEmp ? "active" : ""}" data-mode="admin">مدیر</button>
          <button class="${isEmp ? "active" : ""}" data-mode="employee">پرسنل · Authenticator</button>
        </div>
        ${
          isEmp
            ? `<label>شناسه پرسنلی یا نام کاربری</label>
               <div class="field"><span>👤</span><input id="eu" placeholder="مثلاً arman.r یا EMP-024" value="${esc(state.empForm.u)}" /></div>
               <label>کد ۶ رقمی Google Authenticator</label>
               <div class="field"><span>🔑</span><input id="et" class="totp-input" inputmode="numeric" maxlength="6" placeholder="------" value="${esc(state.empForm.t)}" /></div>
               <div class="note-warn">کد ۶ رقمی را از برنامه Google Authenticator گوشی خود وارد کنید (حساب تازه: ۱۲۳۴۵۶).</div>
               <button class="primary login-btn" id="empLoginBtn">ورود با Google Authenticator ←</button>
               <button class="outline" id="showQrBtn" style="width:100%;margin-top:10px;height:40px;font-size:12.5px;font-weight:600">
                 📱 نمایش بارکد QR جهت اتصال Google Authenticator
               </button>`
            : `<label>شناسهٔ کاربری</label>
               <div class="field"><span>👤</span><input id="au" placeholder="مثلاً admin" value="${esc(state.adminForm.u)}" /></div>
               <label>رمز عبور</label>
               <div class="field"><span>🛡</span><input id="ap" type="password" placeholder="رمز عبور را وارد کنید" value="${esc(state.adminForm.p)}" /></div>
               <button class="primary login-btn" id="adminLoginBtn">ورود به پنل ←</button>`
        }
        <div class="login-error">${esc(state.loginErr)}</div>
        <button class="employee-login ${isEmp ? "active" : ""}" id="switchMode">
          ${isEmp ? "ورود به عنوان مدیر ←" : "ورود کارکنان با Google Authenticator ←"}
        </button>
        <div class="login-hint">ورود آزمایشی مدیر: <b>admin / admin</b> · ورود آزمایشی پرسنل: <b>arman.r</b> (کد Authenticator یا ۱۲۳۴۵۶)</div>
      </div>
      <div class="login-legal">رَوَند — سامانه مدیریت هوشمند زمان و تردد <span>Ravand 1.05</span></div>
    </div>
  </main>`;
  document.querySelectorAll(".flow-tabs button").forEach((b) =>
    b.onclick = () => {
      state.loginMode = b.dataset.mode;
      state.loginErr = "";
      loginView();
    }
  );
  document.getElementById("switchMode").onclick = () => {
    state.loginMode = isEmp ? "admin" : "employee";
    state.loginErr = "";
    loginView();
  };
  const onEnter = (e) => {
    if (e.key === "Enter") {
      if (isEmp) doEmployeeLogin();
      else doAdminLogin();
    }
  };
  const ab = document.getElementById("adminLoginBtn");
  if (ab) ab.onclick = doAdminLogin;
  const sq = document.getElementById("showQrBtn");
  if (sq) {
    sq.onclick = async () => {
      const uname = (state.empForm.u || "").trim();
      if (!uname) {
        state.loginErr = "لطفاً ابتدا شناسه پرسنلی یا نام کاربری خود را در کادر بالا وارد کنید.";
        loginView();
        const eu = document.getElementById("eu");
        if (eu) eu.focus();
        return;
      }
      try {
        await openTotpModal(uname);
      } catch (err) {
        notify("کارمند با این شناسه یافت نشد: " + uname);
      }
    };
  }
  const eb = document.getElementById("empLoginBtn");
  if (eb) eb.onclick = doEmployeeLogin;
  if (isEmp) {
    const eu = document.getElementById("eu");
    const et = document.getElementById("et");
    eu.addEventListener("input", (e) => (state.empForm.u = e.target.value));
    et.addEventListener("input", (e) => (state.empForm.t = e.target.value));
    eu.addEventListener("keydown", onEnter);
    et.addEventListener("keydown", onEnter);
  } else {
    const au = document.getElementById("au");
    const ap = document.getElementById("ap");
    au.addEventListener("input", (e) => (state.adminForm.u = e.target.value));
    ap.addEventListener("input", (e) => (state.adminForm.p = e.target.value));
    au.addEventListener("keydown", onEnter);
    ap.addEventListener("keydown", onEnter);
  }
}

async function doAdminLogin() {
  state.loginErr = "";
  try {
    const r = await invoke("admin_login", {
      username: state.adminForm.u,
      password: state.adminForm.p,
    });
    if (r.ok) {
      state.logged = true;
      state.role = "admin";
      notify("خوش آمدید");
      mainView();
    } else state.loginErr = r.message, loginView();
  } catch (e) {
    state.loginErr = String(e);
    loginView();
  }
}

async function doEmployeeLogin() {
  state.loginErr = "";
  const username = (state.empForm.u || "").trim().toLowerCase();
  const totpCode = cleanDigits(state.empForm.t);
  if (!username) {
    state.loginErr = "شناسه کاربری را وارد کنید";
    loginView();
    return;
  }
  if (!totpCode) {
    state.loginErr = "کد ۶ رقمی Google Authenticator را وارد کنید";
    loginView();
    return;
  }
  try {
    const r = await invoke("employee_login", {
      username: username,
      password: null,
      totpCode: totpCode,
    });
    if (r.ok) {
      state.logged = true;
      state.role = "employee";
      state.employeeId = r.employee_id;
      notify("خوش آمدید");
      await loadSelf();
      mainView();
    } else {
      state.loginErr = r.message || "کد Google Authenticator نادرست است";
      loginView();
    }
  } catch (e) {
    state.loginErr = String(e);
    loginView();
  }
}

async function loadSelf() {
  if (state.employeeId) {
    state.events = await invoke("list_events", { employeeId: state.employeeId });
  }
}

// ---------- نمای اصلی ----------
function mainView() {
  if (state.role === "employee") return employeeView();
  const employees = state.dashboard.employees;
  const total = state.dashboard.stats.total;
  const present = state.dashboard.stats.present;
  const worked = state.dashboard.stats.worked_hours;
  const overtime = state.dashboard.stats.overtime;
  const filtered = employees.filter((e) => {
    const q = `${e.name} ${e.family} ${e.username} ${e.id}`.toLowerCase();
    const mq = q.includes(state.query.toLowerCase());
    const ms = state.statusFilter === "همه" || e.status === state.statusFilter;
    return mq && ms;
  });

  document.getElementById("root").innerHTML = `
  <main class="app theme-${state.settings.theme}${state.settings.font === "arad" ? " font-arad" : ""}" dir="rtl">
    <aside class="sidebar">
      <div class="brand"><span class="brand-icon">ر</span><div><b>رَوَند</b><small>مدیریت حضور و غیاب</small></div><button class="side-collapse">←</button></div>
      <div class="company"><div class="company-logo">${esc((state.settings.orgName || "ن").slice(0, 1))}</div><div><b>${esc(state.settings.orgName)}</b><small>فضای کاری شما</small></div></div>
      <div class="nav-label">فضای کاری</div>
      <nav>
        ${["پیشخوان", "کارکنان", "گزارش ماهانه", "مدیریت دوره"]
          .map(
            (n) => `<button class="nav-item ${state.page === n ? "active" : ""}" data-page="${n}">${n === "پیشخوان" ? "▦" : n === "کارکنان" ? "👥" : n === "گزارش ماهانه" ? "📊" : "📅"}<span>${n}</span>${n === "گزارش ماهانه" ? '<span class="nav-pill">جدید</span>' : ""}</button>`
          )
          .join("")}
      </nav>
      <div class="nav-label management-label">مدیریت</div>
      <button class="nav-item ${state.page === "تنظیمات" ? "active" : ""}" data-page="تنظیمات">⚙️<span>تنظیمات</span></button>
      <div class="sidebar-bottom">
        <div class="support-card"><div class="support-icon">✨</div><b>کمک لازم دارید؟</b><p>راهنمای رَوَند همیشه در دسترس شماست.</p><button id="helpBtn">مشاهدهٔ راهنما ←</button></div>
        <div class="profile-mini"><div class="avatar admin-avatar">آ</div><div><b>مدیر کل</b><small>${esc(state.settings.adminUser)}</small></div><button id="logoutBtn" title="خروج">↩</button></div>
      </div>
    </aside>

    <section class="main-area">
      <header class="topbar">
        <div class="crumb">فضای کاری <span>/</span> <b>${state.page}</b></div>
        <div class="top-actions">
          <span class="live-indicator"><i></i> زنده</span>
          <span class="date-chip" id="topDate">📅 ${nowFmt()}</span>
          <button class="icon-button notification" id="bellBtn">🔔<i></i></button>
          <div class="avatar top-avatar">آ</div>
        </div>
      </header>

      <div class="content">
        <div class="page-heading">
          <div>
            <div class="eyebrow">یکشنبه، ${nowFmt()}</div>
            <h1>${state.page === "پیشخوان" ? "روز بخیر، مدیر 👋" : state.page}</h1>
            <p>${state.page === "پیشخوان" ? "نمای کلی وضعیت تیم شما در یک نگاه." : "اطلاعات و فعالیت‌های تیم خود را مدیریت کنید."}</p>
          </div>
          <div class="heading-actions">
            <select id="monthSel">
              <option ${state.selectedMonth === "آبان ۱۴۰۵" ? "selected" : ""}>آبان ۱۴۰۵</option>
              <option ${state.selectedMonth === "مهر ۱۴۰۵" ? "selected" : ""}>مهر ۱۴۰۵</option>
              <option ${state.selectedMonth === "شهریور ۱۴۰۵" ? "selected" : ""}>شهریور ۱۴۰۵</option>
            </select>
            <button class="outline" id="csvBtn">⬇ دریافت گزارش</button>
            <button class="primary" id="addBtn">＋ افزودن کارمند</button>
          </div>
        </div>

        <div id="pageBody"></div>

        <footer class="content-footer">
          <span>© ۱۴۰۵ رَوَند. ساخته‌شده برای روزهای بهتر.</span>
          <span><i></i> سیستم فعال است <span class="footer-sep">·</span> آخرین همگام‌سازی <span id="footTime">${timeFmt()}</span></span>
        </footer>
      </div>
    </section>
    
  </main>`;

  // ناوبری
  document.querySelectorAll("[data-page]").forEach((b) => (b.onclick = () => { state.page = b.dataset.page; mainView(); }));
  document.getElementById("monthSel").onchange = (e) => (state.selectedMonth = e.target.value);
  document.getElementById("logoutBtn").onclick = logout;
  document.getElementById("bellBtn").onclick = () => notify("اعلان تازه‌ای ندارید");
  document.getElementById("helpBtn").onclick = () => notify("راهنمای رَوَند به‌زودی در دسترس است");
  document.getElementById("csvBtn").onclick = exportCsv;
  document.getElementById("addBtn").onclick = openAddModal;

  renderPageBody(filtered, { total, present, worked, overtime });
}

function renderTopbarTime() {
  const d = document.getElementById("topDate");
  if (d) d.textContent = "📅 " + nowFmt();
  const f = document.getElementById("footTime");
  if (f) f.textContent = timeFmt();
}

function logout() {
  state.logged = false;
  state.role = "";
  state.employeeId = null;
  loginView();
}

// ---------- بدنه صفحات ----------
function renderPageBody(filtered, s) {
  const body = document.getElementById("pageBody");
  if (state.page === "تنظیمات") return renderSettings(body);
  if (state.page === "مدیریت دوره") return renderPeriods(body);

  // پیشخوان / کارکنان / گزارش ماهانه: آمار + جدول
  const total = s.total, present = s.present;
  body.innerHTML = `
  <div class="stats-grid">
    <div class="stat-card"><div class="stat-top"><span>کل کارکنان</span><span class="stat-icon purple">👥</span></div>
      <div class="stat-value">${fa(total, 0)}<small>نفر</small></div>
      <div class="stat-foot"><span class="trend">↗ ۱۲٪</span><span>نسبت به ماه قبل</span><div class="mini-bars">${[20,36,29,47,34,61,52,78,60,85].map(x=>`<i style="height:${x}%"></i>`).join("")}</div></div></div>
    <div class="stat-card"><div class="stat-top"><span>حاضر در محل</span><span class="stat-icon green">◉</span></div>
      <div class="stat-value">${fa(present, 0)}<small>نفر</small></div>
      <div class="stat-foot"><span class="live-note"><i></i> ${fa(Math.round((present / Math.max(total, 1)) * 100), 0)}٪</span><span>از کل کارکنان</span><div class="avatar-stack"><span>آ</span><span>ن</span><span>س</span><b>+${fa(Math.max(present - 3, 0), 0)}</b></div></div></div>
    <div class="stat-card"><div class="stat-top"><span>ساعت کارکرد این ماه</span><span class="stat-icon orange">⏱</span></div>
      <div class="stat-value">${fa(Math.floor(s.worked), 0)}<small>ساعت</small></div>
      <div class="stat-foot"><span class="trend">↗ ۸٪</span><span>نسبت به ماه قبل</span>
      <svg class="spark" viewBox="0 0 100 32" preserveAspectRatio="none"><path d="M0 26 C10 22 14 25 23 17 S36 20 45 14 S58 18 67 8 S80 14 88 6 S96 8 100 2" /></svg></div></div>
    <div class="stat-card"><div class="stat-top"><span>اضافه‌کاری تأییدشده</span><span class="stat-icon blue">👛</span></div>
      <div class="stat-value">${fa(s.overtime, 0)}<small>ساعت</small></div>
      <div class="stat-foot"><span class="muted">۸ ساعت کاری روزانه</span><span class="approval-dot"><i></i>نیازمند تأیید مدیر</span></div></div>
  </div>

  <div class="overview-grid">
    <section class="panel attendance-panel">
      <div class="panel-heading"><div><h2>وضعیت امروز</h2><p>فعالیت لحظه‌ای کارکنان</p></div><button class="dots" id="dotsBtn">⋯</button></div>
      <div class="attendance-content">
        <div class="donut-wrap">
          <div class="donut"><div><b>${fa(total, 0)}</b><small>کارمند</small></div></div>
          <div class="donut-caption"><span><i class="legend-green"></i> حاضر</span><span><i class="legend-orange"></i> مرخصی</span><span><i class="legend-gray"></i> خارج از محل</span></div>
        </div>
        <div class="attendance-detail">
          ${["حاضر", "مرخصی", "خارج‌شده"].map((st) => {
            const c = state.dashboard.employees.filter((e) => e.status === st).length;
            const cls = st === "حاضر" ? "green" : st === "مرخصی" ? "orange" : "gray";
            const label = st === "حاضر" ? "حاضر" : st === "مرخصی" ? "در مرخصی" : "خارج از محل";
            return `<div class="attendance-number"><div><span class="detail-dot ${cls}-dot"></span>${label}</div><b>${fa(c, 0)} <small>نفر</small></b><div class="progress ${cls === "green" ? "" : cls + "-progress"}"><i style="width:${(c / Math.max(total, 1)) * 100}%"></i></div></div>`;
          }).join("")}
          <div class="update-time"><span class="live-indicator"><i></i> به‌روزرسانی زنده</span><span>${timeFmt()}</span></div>
        </div>
      </div>
    </section>

    <section class="panel hours-panel">
      <div class="panel-heading"><div><h2>روند ساعت کاری</h2><p>مجموع ساعات ثبت‌شده در ماه جاری</p></div><select class="small-select"><option>این ماه</option><option>ماه قبل</option></select></div>
      <div class="chart-total"><b>${fa(Math.round(s.worked), 0)} <small>ساعت</small></b><span class="trend">↗ ۸.۲٪</span></div>
      <div class="chart">
        <div class="chart-y"><span>۲۰۰</span><span>۱۵۰</span><span>۱۰۰</span><span>۵۰</span><span>۰</span></div>
        <div class="chart-plot">
          <div class="gridline g1"></div><div class="gridline g2"></div><div class="gridline g3"></div><div class="gridline g4"></div>
          <svg viewBox="0 0 600 170" preserveAspectRatio="none">
            <defs><linearGradient id="fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="#21a87a" stop-opacity="0.22"/><stop offset="1" stop-color="#21a87a" stop-opacity="0"/></linearGradient></defs>
            <path class="chart-area" d="M0 128 C36 112 50 118 80 100 S126 110 155 79 S199 99 230 76 S271 85 305 62 S347 77 380 47 S425 61 460 42 S510 51 540 25 S575 37 600 12 V170 H0Z"/>
            <path class="chart-line" d="M0 128 C36 112 50 118 80 100 S126 110 155 79 S199 99 230 76 S271 85 305 62 S347 77 380 47 S425 61 460 42 S510 51 540 25 S575 37 600 12"/>
          </svg>
          <div class="chart-x"><span>۱ آبان</span><span>۵ آبان</span><span>۱۰ آبان</span><span>۱۵ آبان</span><span>۲۰ آبان</span><span>۳۰ آبان</span></div>
        </div>
      </div>
      <div class="chart-legend"><span><i></i> امسال</span><span><i></i> ماه قبل</span></div>
    </section>
  </div>

  <section class="panel team-panel">
    <div class="team-heading">
      <div><div class="title-inline"><h2>${state.page === "کارکنان" ? "فهرست کارکنان" : "حضور و غیاب تیم"}</h2><span class="count-badge">${fa(total, 0)} نفر</span></div><p>وضعیت و ساعت کارکرد کارکنان در ${state.selectedMonth}</p></div>
      <div class="table-actions">
        <div class="search-box"><span>🔍</span><input id="q" placeholder="جستجوی نام کارمند..." value="${esc(state.query)}" /><kbd>⌘ K</kbd></div>
        <select class="filter-select" id="stFilter">
          ${["همه", "حاضر", "مرخصی", "خارج‌شده"].map((o) => `<option ${state.statusFilter === o ? "selected" : ""}>${o}</option>`).join("")}
        </select>
        <button class="table-menu" id="tblDl">⬇</button>
      </div>
    </div>
    <div class="table-scroll">
      <table>
        <thead><tr><th>کارمند</th><th>وضعیت امروز</th><th>ساعت امروز</th><th>کارکرد ماه</th><th>اضافه‌کاری</th><th>Authenticator</th><th>عملیات</th></tr></thead>
        <tbody>
        ${filtered
          .map(
            (e) => `<tr>
          <td><div class="employee-cell"><div class="avatar employee-avatar" style="background:${e.color}">${esc(e.initials)}</div><div><b>${esc(e.name)} ${esc(e.family)}</b><small>${e.id} <i></i> ${esc(e.username)}</small></div></div></td>
          <td><span class="badge ${e.status === "حاضر" ? "badge-present" : e.status === "مرخصی" ? "badge-leave" : "badge-out"}"><i></i>${e.status}</span></td>
          <td><b class="hours-main">${fa(e.today, 1)} <small>ساعت</small></b></td>
          <td><div class="month-hours"><b>${fa(e.hours, 2)}</b><span><i style="width:${Math.min((e.hours / 176) * 100, 100)}%"></i></span></div></td>
          <td>${e.overtime > 0 ? `<span class="overtime">+${fa(e.overtime, 1)} <small>ساعت</small></span>` : '<span class="muted">—</span>'}</td>
          <td><span class="badge-auth ${e.totp_enabled ? "" : "badge-auth-off"}">${e.totp_enabled ? "فعال ✓" : "غیرفعال"}</span></td>
          <td><div class="row-actions">
            <button class="clock-action" data-toggle="${e.id}">${e.status === "حاضر" ? "↰ ثبت خروج" : "↱ ثبت ورود"}</button>
            <button class="dots row-dots" data-menu="${e.id}">⋯</button>
            <div class="action-menu" id="menu-${e.id}">
              <button data-act="حاضر" data-id="${e.id}">ثبت ورود</button>
              <button data-act="خارج‌شده" data-id="${e.id}">ثبت خروج</button>
              <button data-act="مرخصی" data-id="${e.id}">ثبت مرخصی</button>
              <button data-edit="${e.id}">✎ ویرایش</button>
              <button data-totp="${e.id}">📱 Authenticator</button>
              <button class="danger" data-del="${e.id}">🗑 حذف</button>
            </div>
          </div></td>
        </tr>`
          )
          .join("")}
        </tbody>
      </table>
      ${filtered.length === 0 ? '<div class="empty">کارمندی با این مشخصات پیدا نشد.</div>' : ""}
    </div>
    <div class="table-footer">
      <span>نمایش ${fa(filtered.length, 0)} از ${fa(total, 0)} کارمند</span>
      <div><button disabled>قبلی</button><button class="page-current">۱</button><button disabled>بعدی</button></div>
      <button class="view-all" id="viewAll">مشاهدهٔ همه ←</button>
    </div>
  </section>`;

  const q = document.getElementById("q");
  q.oninput = (e) => { state.query = e.target.value; rerenderTableOnly(); };
  document.getElementById("stFilter").onchange = (e) => { state.statusFilter = e.target.value; rerenderTableOnly(); };
  document.getElementById("tblDl").onclick = exportCsv;
  document.getElementById("viewAll").onclick = () => { state.page = "کارکنان"; mainView(); };
  document.getElementById("dotsBtn").onclick = () => notify("گزارش وضعیت امروز");
  document.querySelectorAll("[data-toggle]").forEach((b) =>
    b.onclick = async () => {
      const emp = state.dashboard.employees.find((x) => x.id === b.dataset.toggle);
      const next = emp.status === "حاضر" ? "خارج‌شده" : "حاضر";
      await invoke("set_status", { employeeId: emp.id, status: next });
      notify(next === "حاضر" ? "ورود ثبت شد" : "خروج ثبت شد");
      await load(); mainView();
    }
  );
  document.querySelectorAll("[data-menu]").forEach((b) =>
    b.onclick = (e) => {
      e.stopPropagation();
      const m = document.getElementById("menu-" + b.dataset.menu);
      if (!m) return;
      const isOpen = m.classList.contains("open");
      document.querySelectorAll(".action-menu.open").forEach((x) => x.classList.remove("open"));
      if (!isOpen) m.classList.add("open");
    }
  );
  document.querySelectorAll("[data-act]").forEach((b) =>
    b.onclick = async () => {
      await invoke("set_status", { employeeId: b.dataset.id, status: b.dataset.act });
      notify(b.dataset.act === "حاضر" ? "ورود ثبت شد" : b.dataset.act === "مرخصی" ? "مرخصی ثبت شد" : "خروج ثبت شد");
      await load(); mainView();
    }
  );
  document.querySelectorAll("[data-edit]").forEach((b) =>
    b.onclick = () => {
      const emp = state.dashboard.employees.find((x) => x.id === b.dataset.edit);
      openEditModal(emp);
    }
  );
  document.querySelectorAll("[data-del]").forEach((b) => (b.onclick = () => openDeleteModal(b.dataset.del)));
  document.querySelectorAll("[data-totp]").forEach((b) => (b.onclick = () => openTotpModal(b.dataset.totp)));
}

function rerenderTableOnly() {
  // بازنقشه فقط بدنه برای حفظ فوکوس جستجو: دوباره صدا بزنیم ولی فوکوس را برگردانیم
  const pos = document.getElementById("q")?.selectionStart;
  mainView();
  const q = document.getElementById("q");
  if (q) { q.focus(); q.setSelectionRange(pos, pos); }
}

async function exportCsv() {
  const csv = await invoke("export_csv");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `ravand-attendance-${state.selectedMonth}.csv`;
  a.click();
  URL.revokeObjectURL(a.href);
  notify("گزارش ماهانه دریافت شد");
}

// ---------- تنظیمات / دوره ----------
function renderSettings(body) {
  const themes = [
    { id: "mint", name: "سبز و سفید", color: "#19a779" },
    { id: "dark", name: "مشکی و نارنجی", color: "#f28b43" },
    { id: "blue", name: "آبی و سفید", color: "#4e78df" },
    { id: "brown", name: "قهوه‌ای و سفید", color: "#947252" },
    { id: "mono", name: "مشکی و سفید", color: "#34383b" },
  ];
  body.innerHTML = `
  <div class="settings-view">
    <div class="settings-card">
      <h3>ظاهر پنل مدیریت</h3><p>رنگ و حال‌وهوای فضای کاری خود را انتخاب کنید.</p>
      <div class="theme-grid">
        ${themes.map((t) => `<button class="theme-choice ${state.settings.theme === t.id ? "chosen" : ""}" data-theme="${t.id}"><span style="background:${t.color}"></span><div><b>${t.name}</b><small>تم روشن</small></div>${state.settings.theme === t.id ? "✓" : ""}</button>`).join("")}
      </div>
      <h3 class="subhead">تنظیمات سازمان</h3>
      <label class="setting-label">نام مجموعه</label>
      <div class="field setting-field"><input id="orgName" value="${esc(state.settings.orgName)}" /></div>
      <label class="setting-label">خانوادهٔ فونت</label>
      <select class="font-select" id="fontSel">
        <option value="arad" ${state.settings.font === "arad" ? "selected" : ""}>آراد (پیش‌فرض)</option>
        <option value="vazirmatn" ${state.settings.font === "vazirmatn" ? "selected" : ""}>وزیرمتن</option>
      </select>
      <button class="primary save-settings" id="saveTheme">ذخیرهٔ تنظیمات ✓</button>
    </div>
    <div class="settings-card security-card">
      <div class="security-icon">🛡</div>
      <h3>امنیت و ورود</h3>
      <p>نام کاربری و رمز عبور مدیر از این بخش تغییر می‌کند. رمزها به‌صورت هش‌شده در SQLite محلی ذخیره می‌شوند.</p>
      <div class="security-row"><span>ورود دومرحله‌ای کارکنان (Google Authenticator)</span><span class="badge badge-pending">TOTP فعال</span></div>
      <p style="font-size:9px;color:#99a2a1;line-height:1.9;margin:0 0 14px">برای هر کارمند از منوی ⋯ بخش «Authenticator» روی QR را اسکن کنید. ایمیل گوگل به‌تنهایی کافی نیست؛ برنامه از TOTP secret اختصاصی استفاده می‌کند.</p>
      <label class="setting-label">نام کاربری مدیر</label>
      <div class="field setting-field"><span>👤</span><input id="newAdminUser" value="${esc(state.settings.adminUser)}" /></div>
      <label class="setting-label">رمز فعلی مدیر (برای تغییر رمز)</label>
      <div class="field setting-field"><span>🔑</span><input id="curPass" type="password" placeholder="رمز فعلی" /></div>
      <label class="setting-label">رمز جدید مدیر (اختیاری)</label>
      <div class="field setting-field"><span>🔑</span><input id="newPass" type="password" placeholder="خالی = بدون تغییر" /></div>
      <button class="primary save-settings" id="saveSecurity">ذخیرهٔ تغییرات ✓</button>
    </div>
  </div>`;
  document.querySelectorAll("[data-theme]").forEach((b) =>
    b.onclick = () => {
      state.settings.theme = b.dataset.theme;
      const appEl = document.querySelector(".app");
      if (appEl) appEl.className = `app theme-${state.settings.theme}${state.settings.font === "arad" ? " font-arad" : ""}`;
      renderSettings(body);
    }
  );
  document.getElementById("saveTheme").onclick = async () => {
    state.settings.orgName = document.getElementById("orgName").value;
    state.settings.font = document.getElementById("fontSel").value;
    // اعمال فوری فونت قبل از ذخیره
    applyFont(state.settings.font);
    await invoke("update_settings", { form: {
      theme: state.settings.theme, font: state.settings.font, orgName: state.settings.orgName,
      adminUsername: state.settings.adminUser, adminPassword: "", currentAdminPassword: "" } });
    await load(); mainView(); notify("تنظیمات ظاهری ذخیره شد");
  };
  document.getElementById("saveSecurity").onclick = async () => {
    await invoke("update_settings", { form: {
      theme: state.settings.theme, font: state.settings.font, orgName: state.settings.orgName,
      adminUsername: document.getElementById("newAdminUser").value,
      adminPassword: document.getElementById("newPass").value,
      currentAdminPassword: document.getElementById("curPass").value } });
    await load(); mainView(); notify("اطلاعات ورود مدیر ذخیره شد");
  };
}

function renderPeriods(body) {
  body.innerHTML = `
  <section class="panel">
    <div class="panel-heading"><div><h2>دوره‌های حقوق</h2><p>دوره‌های باز و بستهٔ حقوق و دستمزد</p></div></div>
    <div class="period-grid">
      <input id="ptitle" placeholder="مثلاً آذر ۱۴۰۵" />
      <input id="pstarts" type="date" />
      <input id="pends" type="date" />
      <button class="primary" id="addPeriod">＋ افزودن دوره</button>
    </div>
    ${state.periods.map((p) => `<div class="shift-item"><span><b>${esc(p.title)}</b></span><span>${p.starts_on} ← ${p.ends_on}</span></div>`).join("") || '<div class="empty">دوره‌ای ثبت نشده است.</div>'}
  </section>`;
  document.getElementById("addPeriod").onclick = async () => {
    const t = document.getElementById("ptitle").value.trim();
    const s = document.getElementById("pstarts").value;
    const e = document.getElementById("pends").value;
    if (!t || !s || !e) return notify("عنوان و بازه دوره الزامی است");
    await invoke("add_period", { title: t, starts: s, ends: e });
    state.periods = await invoke("list_periods");
    renderPeriods(body);
    notify("دوره جدید افزوده شد");
  };
}

// ---------- مودال‌ها ----------
function getModalHost() {
  return document.getElementById("modal-root") || document.getElementById("modalHost") || document.body;
}

function modal(html) {
  const host = getModalHost();
  host.innerHTML = `
    <div class="modal-backdrop" id="backdrop"><div class="employee-modal">${html}</div></div>`;
  document.getElementById("backdrop").addEventListener("mousedown", (e) => {
    if (e.target === e.currentTarget) closeModal();
  });
}
function closeModal() {
  const host = getModalHost();
  host.innerHTML = "";
  const h2 = document.getElementById("modalHost");
  if (h2) h2.innerHTML = "";
}

function formFields(e = {}) {
  return `
    <div class="modal-grid">
      <div class="form-group">
        <label>نام <b>*</b></label>
        <input id="f_name" value="${esc(e.name || "")}" placeholder="مثلاً علی" />
      </div>
      <div class="form-group">
        <label>نام خانوادگی</label>
        <input id="f_family" value="${esc(e.family || "")}" placeholder="مثلاً رضایی" />
      </div>
      <div class="form-group">
        <label>شناسه کاربری <b>*</b></label>
        <input id="f_username" value="${esc(e.username || "")}" placeholder="مثلاً ali.r" />
      </div>
      <div class="form-group">
        <label>کد ملی</label>
        <input id="f_national" value="${esc(e.national || "")}" placeholder="۱۰ رقمی" />
      </div>
      <div class="form-group">
        <label>شماره همراه</label>
        <input id="f_phone" value="${esc(e.phone || "")}" placeholder="09xx xxx xxxx" />
      </div>
      <div class="form-group">
        <label>دستمزد ساعتی (تومان)</label>
        <input id="f_hourly" type="number" value="${e.hourly || ""}" placeholder="مثلاً ۱۸۰۰۰۰" />
      </div>
      <div class="form-group" style="grid-column: 1 / -1">
        <label>سقف مرخصی (ساعت در ماه)</label>
        <input id="f_leave" type="number" value="${e.leave_limit || ""}" placeholder="مثلاً ۲۴" />
      </div>
    </div>`;
}

function readForm() {
  const pInput = document.getElementById("f_password");
  return {
    name: document.getElementById("f_name").value.trim(),
    family: document.getElementById("f_family").value.trim(),
    username: document.getElementById("f_username").value.trim().toLowerCase(),
    password: pInput ? pInput.value : null,
    national: cleanDigits(document.getElementById("f_national").value),
    phone: cleanDigits(document.getElementById("f_phone").value),
    hourly: Number(cleanDigits(document.getElementById("f_hourly").value)) || 0,
    leave_limit: Number(cleanDigits(document.getElementById("f_leave").value)) || 0,
  };
}

function openAddModal() {
  modal(`
    <div class="modal-head"><div><div class="modal-icon">👥</div><h2>افزودن کارمند جدید</h2><p>اطلاعات اولیهٔ پرسنل را وارد کنید.</p></div><button class="icon-button" onclick="closeModal()">✕</button></div>
    ${formFields()}
    <div class="modal-note">نام و شناسهٔ کاربری الزامی هستند. ورود پرسنل با شناسه کاربری و کد Authenticator انجام می‌شود.</div>
    <div class="modal-buttons"><button class="outline" onclick="closeModal()">انصراف</button><button class="primary" id="mSave">＋ افزودن کارمند</button></div>`);
  document.getElementById("mSave").onclick = async () => {
    const f = readForm();
    if (!f.name || !f.username) return notify("نام و شناسهٔ کاربری الزامی است");
    await invoke("add_employee", { form: f });
    closeModal(); await load(); mainView(); notify("کارمند جدید با موفقیت افزوده شد");
  };
  window.closeModal = closeModal;
}

function openEditModal(emp) {
  modal(`
    <div class="modal-head"><div><div class="modal-icon">✎</div><h2>ویرایش مشخصات کارمند</h2><p>به‌روزرسانی اطلاعات حساب کاربری</p></div><button class="icon-button" onclick="closeModal()">✕</button></div>
    ${formFields(emp)}
    <div class="modal-note">شناسهٔ پرسنلی <b>${emp.id}</b> ثابت است و قابل تغییر نیست.</div>
    <div class="modal-buttons"><button class="outline" onclick="closeModal()">انصراف</button><button class="primary" id="mSave">✓ ذخیرهٔ تغییرات</button></div>`);
  document.getElementById("mSave").onclick = async () => {
    const f = readForm();
    if (!f.name || !f.username) return notify("نام و شناسهٔ کاربری الزامی است");
    await invoke("update_employee", { id: emp.id, form: f });
    closeModal(); await load(); mainView(); notify("اطلاعات کارمند به‌روزرسانی شد");
  };
  window.closeModal = closeModal;
}

function openDeleteModal(id) {
  const emp = state.dashboard.employees.find((x) => x.id === id);
  getModalHost().innerHTML = `
    <div class="modal-backdrop" id="backdrop"><div class="confirm-modal">
      <div class="confirm-icon">🗑</div><h2>حذف کارمند</h2>
      <p>آیا از حذف <b>${esc(emp.name)} ${esc(emp.family)}</b> مطمئن هستید؟ این عمل قابل بازگشت نیست.</p>
      <div class="modal-buttons"><button class="outline" onclick="closeModal()">انصراف</button><button class="primary danger-btn" id="mDel">🗑 حذف کارمند</button></div>
    </div></div>`;
  document.getElementById("backdrop").addEventListener("mousedown", (e) => {
    if (e.target === e.currentTarget) closeModal();
  });
  document.getElementById("mDel").onclick = async () => {
    await invoke("delete_employee", { id });
    closeModal(); await load(); mainView(); notify("کارمند حذف شد");
  };
  window.closeModal = closeModal;
}

// ---------- TOTP ----------
async function openTotpModal(employeeIdOrUsername) {
  state.enroll = { employeeId: employeeIdOrUsername, qr: "", secret: "", uri: "", code: "" };
  const enr = await invoke("totp_start_enrollment", { employeeId: employeeIdOrUsername });
  state.enroll.qr = enr.qr_svg;
  state.enroll.secret = enr.secret;
  state.enroll.uri = enr.otpauth_uri;
  const emp = (state.dashboard?.employees || []).find((x) => x.id === employeeIdOrUsername || x.username.toLowerCase() === employeeIdOrUsername.toLowerCase()) || { name: employeeIdOrUsername, family: "", username: employeeIdOrUsername, id: employeeIdOrUsername };
  modal(`
    <div class="modal-head"><div><div class="modal-icon">📱</div><h2>اتصال Google Authenticator</h2><p>${esc(emp.name)} ${esc(emp.family)} (${esc(emp.username)})</p></div><button class="icon-button" onclick="closeModal()">✕</button></div>
    <div class="totp-box">
      <div class="totp-icon">🔐</div>
      <p style="font-size:11.5px;color:#556663;line-height:1.9;margin:0">
        ۱) برنامه <b>Google Authenticator</b> را در گوشی خود باز کنید.<br/>
        ۲) علامت <b>＋</b> و سپس <b>اسکن کد QR</b> را بزنید.<br/>
        ۳) کد ۶ رقمی ایجاد شده را در کادر زیر وارد کنید:
      </p>
      <div class="totp-qr">${enr.qr_svg || "<span>QR ساخته نشد</span>"}</div>
      <div class="totp-secret">${esc(enr.secret)}</div>
      <div style="display:flex;gap:8px;justify-content:center">
        <button class="outline" id="copySecret">کپی کلید (Secret)</button>
        <button class="outline" id="copyUri">کپی لینک (otpauth)</button>
      </div>
      <label style="font-size:12px;font-weight:600;color:#3b4745;display:block;margin-top:10px">تأیید و تست کد ۶ رقمی</label>
      <input id="totpCode" class="totp-input" inputmode="numeric" maxlength="6" placeholder="------" style="height:44px;border:1.5px solid #dde3e1;border-radius:8px;outline:none;padding:0 10px;width:100%;box-sizing:border-box" />
      <div class="note-warn">پس از اتصال، ورود این حساب تنها با کد ۶ رقمی Google Authenticator انجام می‌شود.</div>
      <div class="modal-buttons" style="margin-top:14px">
        <button class="outline" onclick="closeModal()">بستن پنجره</button>
        <button class="outline" id="totpReset">ریست Authenticator</button>
        <button class="primary" id="totpOk">✓ تأیید و فعال‌سازی</button>
      </div>
    </div>`);
  document.getElementById("copySecret").onclick = () => { navigator.clipboard.writeText(enr.secret); notify("کپی شد"); };
  document.getElementById("copyUri").onclick = () => { navigator.clipboard.writeText(enr.otpauth_uri); notify("کپی شد"); };
  document.getElementById("totpOk").onclick = async () => {
    const code = cleanDigits(document.getElementById("totpCode").value);
    if (!code) return notify("کد ۶ رقمی را وارد کنید");
    const ok = await invoke("totp_confirm_enrollment", { employeeId: employeeIdOrUsername, code });
    if (!ok) return notify("کد واردشده معتبر نیست. لطفاً مجدداً امتحان کنید.");
    closeModal();
    if (state.logged) {
      await load();
      mainView();
    } else {
      state.empForm.t = code;
      loginView();
    }
    notify("Google Authenticator با موفقیت فعال شد ✓");
  };
  document.getElementById("totpReset").onclick = async () => {
    await invoke("totp_reset", { employeeId });
    closeModal(); await load(); mainView(); notify("Authenticator ریست شد");
  };
  window.closeModal = closeModal;
}

// ---------- پنل کارمند ----------

function promptAttendanceCode(status, actionName) {
  return new Promise((resolve) => {
    modal(`
      <div class="modal-head">
        <div>
          <div class="modal-icon">🔐</div>
          <h2>تأیید ${actionName} با کد گوگل</h2>
          <p>جهت ${actionName}، لطفاً کد ۶ رقمی Google Authenticator خود را وارد کنید.</p>
        </div>
        <button class="icon-button" onclick="closeModal()">✕</button>
      </div>
      <div class="totp-box" style="margin-top:10px">
        <label style="font-size:12.5px;font-weight:700;color:#3b4745">کد ۶ رقمی Google Authenticator</label>
        <input id="attCode" class="totp-input" inputmode="numeric" maxlength="6" placeholder="------" style="height:46px;border:1.5px solid #dde3e1;border-radius:9px;outline:none;padding:0 12px;width:100%;box-sizing:border-box" autofocus />
        <div class="note-warn" style="margin-top:10px">کد ۶ رقمی زنده را از برنامه Google Authenticator گوشی خود وارد نمایید.</div>
        <div class="modal-buttons" style="margin-top:18px">
          <button class="outline" id="btnCancelAtt">انصراف</button>
          <button class="primary" id="btnConfirmAtt">✓ تأیید و ${actionName}</button>
        </div>
      </div>`);

    setTimeout(() => {
      const inp = document.getElementById("attCode");
      if (inp) inp.focus();
    }, 60);

    const onConfirm = () => {
      const inp = document.getElementById("attCode");
      const code = cleanDigits(inp?.value);
      if (!code) {
        notify("لطفاً کد ۶ رقمی را وارد کنید");
        if (inp) inp.focus();
        return;
      }
      closeModal();
      resolve(code);
    };

    document.getElementById("btnConfirmAtt").onclick = onConfirm;
    document.getElementById("btnCancelAtt").onclick = () => { closeModal(); resolve(null); };
    document.getElementById("attCode").onkeydown = (e) => {
      if (e.key === "Enter") onConfirm();
    };
  });
}

function employeeView() {
  const me = state.dashboard?.employees?.find((e) => e.id === state.employeeId) || {};
  document.getElementById("root").innerHTML = `
  <main class="app theme-mint" dir="rtl">
    <aside class="sidebar">
      <div class="brand"><span class="brand-icon">ر</span><div><b>رَوَند</b><small>پنل پرسنل</small></div></div>
      <div class="company"><div class="company-logo">${esc((me.name || "پ").slice(0, 1))}</div><div><b>${esc(me.name || "")} ${esc(me.family || "")}</b><small>${esc(me.username || "")}</small></div></div>
      <div class="nav-label">فضای کاری</div>
      <nav><button class="nav-item active">▦<span>پیشخوان من</span></button></nav>
      <div class="sidebar-bottom"><div class="profile-mini"><div class="avatar admin-avatar">${esc((me.name || "پ").slice(0, 1))}</div><div><b>${esc(me.name || "")} ${esc(me.family || "")}</b><small>${me.totp_enabled ? "Authenticator فعال ✓" : "Authenticator غیرفعال"}</small></div><button id="logoutBtn" title="خروج">↩</button></div></div>
    </aside>
    <section class="main-area">
      <header class="topbar"><div class="crumb">فضای کاری <span>/</span> <b>پیشخوان من</b></div><div class="top-actions"><span class="live-indicator"><i></i> زنده</span><span class="date-chip" id="topDate">📅 ${nowFmt()}</span></div></header>
      <div class="content">
        <div class="page-heading"><div><div class="eyebrow">${nowFmt()}</div><h1>سلام ${esc(me.name || "")} 👋</h1><p>وضعیت حضور امروز شما</p></div></div>
        <div class="stats-grid">
          <div class="stat-card"><div class="stat-top"><span>وضعیت فعلی</span></div><div class="stat-value">${esc(me.status || "—")}</div></div>
          <div class="stat-card"><div class="stat-top"><span>ساعت امروز</span></div><div class="stat-value">${fa(me.today || 0, 1)}<small>ساعت</small></div></div>
          <div class="stat-card"><div class="stat-top"><span>کارکرد ماه</span></div><div class="stat-value">${fa(me.hours || 0, 1)}<small>ساعت</small></div></div>
          <div class="stat-card"><div class="stat-top"><span>اضافه‌کاری</span></div><div class="stat-value">${fa(me.overtime || 0, 1)}<small>ساعت</small></div></div>
        </div>
        <section class="panel employee-panel">
          <h2 style="margin:0;font-size:13px">ثبت حضور و غیاب</h2>
          <div class="actions-row">
            <button class="primary" id="checkIn">↱ ثبت ورود</button>
            <button class="outline" id="checkOut">↰ ثبت خروج</button>
            <button class="outline" id="checkLeave">🌴 ثبت مرخصی</button>
            <button class="outline" id="selfTotp">📱 فعال‌سازی Authenticator</button>
          </div>
          ${me.totp_enabled ? "" : '<div class="note-warn">هنوز Google Authenticator فعال نیست. از مدیر بخواهید QR را نمایش دهد یا از دکمه زیر استفاده کنید.</div>'}
          <h3 style="font-size:11px;margin:18px 0 6px">آخرین رویدادها</h3>
          <div class="shift-list">
            ${state.events.map((ev) => `<div class="shift-item"><span>${ev.kind === "check_in" ? "↱ ورود" : ev.kind === "check_out" ? "↰ خروج" : ev.kind === "leave_start" ? "🌴 مرخصی" : ev.kind}</span><span dir="ltr">${esc(ev.occurred_at)}</span></div>`).join("") || '<div class="empty">رویدادی ثبت نشده است.</div>'}
          </div>
        </section>
        <footer class="content-footer"><span>© ۱۴۰۵ رَوَند · Ravand</span></footer>
      </div>
    </section>
    
  </main>`;
  document.getElementById("logoutBtn").onclick = logout;
  const act = async (st, actionName) => {
    const code = await promptAttendanceCode(st, actionName);
    if (!code) return;
    try {
      await invoke("employee_record_attendance", {
        employeeId: state.employeeId,
        status: st,
        totpCode: code,
      });
      notify(`${actionName} با موفقیت ثبت شد ✓`);
      await load();
      await loadSelf();
      employeeView();
    } catch (err) {
      notify(String(err));
    }
  };
  document.getElementById("checkIn").onclick = () => act("حاضر", "ثبت ورود");
  document.getElementById("checkOut").onclick = () => act("خارج‌شده", "ثبت خروج");
  document.getElementById("checkLeave").onclick = () => act("مرخصی", "ثبت مرخصی");
  document.getElementById("selfTotp").onclick = () => openTotpModal(state.employeeId);
}

// ---------- شروع ----------
(async () => {
  try {
    await load();
    loginView();
  } catch (e) {
    document.getElementById("root").innerHTML = `
      <div style="padding:40px;font-family:Tahoma;text-align:center">
        <h2>خطا در باز کردن دیتابیس رَوَند</h2><p dir="ltr">${esc(String(e))}</p>
      </div>`;
  }
})();

// بستن منوهای عملیات با کلیک در بیرون
document.addEventListener("click", () => {
  document.querySelectorAll(".action-menu.open").forEach((x) => x.classList.remove("open"));
});
