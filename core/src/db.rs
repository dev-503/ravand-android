//! لایه دیتابیس SQLite محلی ویندوز
//! مسیر دیتابیس: کنار فایل exe (ravand.db) و در نبود آن %APPDATA%\Ravand\ravand.db

use rusqlite::{params, Connection, Result as SqlResult};
use std::path::PathBuf;

use crate::auth;
use crate::models::*;

const PALETTE: &[&str] = &[
    "#dff3eb", "#f3e8ff", "#fff0d9", "#e1edff", "#ffe4e6", "#e9e6ff", "#fdeee8", "#e6f7f2",
];

fn db_path() -> PathBuf {
    if let Ok(p) = std::env::var("RAVAND_DB_PATH") {
        if !p.trim().is_empty() {
            return PathBuf::from(p);
        }
    }
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            // در حالت توسعه (cargo run)، کنار exe ممکن است read-only نباشد؛ fallback پایین‌تر
            let dev_marker = dir.join("deps");
            if dev_marker.exists() {
                // dev: exe داخل target/debug — دیتابیس را در پوشه پروژه می‌خواهیم
                if let Some(proj) = dir.ancestors().find(|a| a.join("Cargo.toml").exists()) {
                    return proj.join("ravand.db");
                }
            }
            return dir.join("ravand.db");
        }
    }
    if let Ok(appdata) = std::env::var("APPDATA") {
        let dir = PathBuf::from(appdata).join("Ravand");
        let _ = std::fs::create_dir_all(&dir);
        return dir.join("ravand.db");
    }
    PathBuf::from("ravand.db")
}

pub fn open() -> SqlResult<Connection> {
    let path = db_path();
    let conn = Connection::open(&path)?;
    conn.execute_batch(
        "
        PRAGMA journal_mode=WAL;
        PRAGMA foreign_keys=ON;
        PRAGMA synchronous=NORMAL;
        ",
    )?;
    migrate(&conn)?;
    seed(&conn)?;
    Ok(conn)
}

fn migrate(conn: &Connection) -> SqlResult<()> {
    conn.execute_batch(
        "
        CREATE TABLE IF NOT EXISTS profiles (
          id TEXT PRIMARY KEY,
          username TEXT NOT NULL UNIQUE COLLATE NOCASE,
          first_name TEXT NOT NULL,
          last_name TEXT NOT NULL DEFAULT '',
          password_hash TEXT NOT NULL,
          role TEXT NOT NULL DEFAULT 'employee' CHECK (role IN ('admin','assistant','accountant','employee')),
          phone TEXT,
          national_id TEXT,
          hourly_rate INTEGER,
          leave_limit_minutes INTEGER,
          leave_taken_minutes INTEGER NOT NULL DEFAULT 0,
          month_hours REAL NOT NULL DEFAULT 0,
          today_hours REAL NOT NULL DEFAULT 0,
          overtime_hours REAL NOT NULL DEFAULT 0,
          status TEXT NOT NULL DEFAULT 'خارج‌شده' CHECK (status IN ('حاضر','مرخصی','خارج‌شده')),
          initials TEXT NOT NULL DEFAULT '',
          color TEXT NOT NULL DEFAULT '#dff3eb',
          totp_secret TEXT,
          totp_pending TEXT,
          totp_enabled INTEGER NOT NULL DEFAULT 0,
          created_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
        );
        CREATE INDEX IF NOT EXISTS idx_profiles_username ON profiles(username);
        CREATE INDEX IF NOT EXISTS idx_profiles_role ON profiles(role);

        CREATE TABLE IF NOT EXISTS attendance_events (
          id TEXT PRIMARY KEY,
          employee_id TEXT NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
          kind TEXT NOT NULL CHECK (kind IN ('check_in','check_out','leave_start','leave_end','auto_checkout')),
          occurred_at TEXT NOT NULL DEFAULT (datetime('now','localtime')),
          recorded_by TEXT REFERENCES profiles(id),
          note TEXT,
          needs_explanation INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS idx_attendance_emp_time ON attendance_events(employee_id, occurred_at);

        CREATE TABLE IF NOT EXISTS payroll_periods (
          id TEXT PRIMARY KEY,
          title TEXT NOT NULL,
          starts_on TEXT NOT NULL,
          ends_on TEXT NOT NULL CHECK (ends_on >= starts_on),
          created_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
        );

        CREATE TABLE IF NOT EXISTS daily_reports (
          id TEXT PRIMARY KEY,
          employee_id TEXT NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
          work_date TEXT NOT NULL,
          body TEXT NOT NULL,
          created_at TEXT NOT NULL DEFAULT (datetime('now','localtime')),
          UNIQUE(employee_id, work_date)
        );

        CREATE TABLE IF NOT EXISTS app_settings (
          id INTEGER PRIMARY KEY CHECK (id = 1),
          organization_name TEXT NOT NULL DEFAULT 'نوآوران فردا',
          theme TEXT NOT NULL DEFAULT 'mint' CHECK (theme IN ('mint','dark','blue','brown','mono')),
          font_family TEXT NOT NULL DEFAULT 'arad',
          admin_username TEXT NOT NULL DEFAULT 'admin',
          admin_password_hash TEXT NOT NULL DEFAULT '',
          updated_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
        );
        INSERT OR IGNORE INTO app_settings (id) VALUES (1);
        UPDATE app_settings SET font_family = 'arad' WHERE font_family = 'vazirmatn';
        ",
    )
}

fn seed(conn: &Connection) -> SqlResult<()> {
    // مدیر پیش‌فرض admin/admin (در اولین اجرا هش می‌شود؛ در README گفته شده تغییر بدهید)
    let mut stmt = conn.prepare("SELECT admin_password_hash FROM app_settings WHERE id=1")?;
    let hash: String = stmt.query_row([], |r| r.get(0))?;
    if hash.is_empty() {
        let h = auth::hash_password("admin").unwrap_or_else(|_| "admin".into());
        conn.execute(
            "UPDATE app_settings SET admin_password_hash=?1 WHERE id=1",
            params![h],
        )?;
    }

    let count: i64 = conn.query_row("SELECT COUNT(*) FROM profiles", [], |r| r.get(0))?;
    if count > 0 {
        return Ok(());
    }

    // (id, name, family, username, phone, status, hours, today, overtime, hourly, leaveLimit_h, leaveTaken_h)
    let rows = [
        ("EMP-024", "آرمان", "رضایی", "arman.r", Some("0912 345 6789"), "حاضر", 148.5, 6.2, 4.5, Some(180_000), Some(24), 6.0),
        ("EMP-018", "نگار", "احمدی", "negar.a", Some("0935 120 4488"), "حاضر", 136.25, 5.8, 0.0, None, None, 0.0),
        ("EMP-031", "پارسا", "محمدی", "parsa.m", None, "مرخصی", 122.0, 0.0, 2.0, Some(210_000), None, 0.0),
        ("EMP-012", "سارا", "کریمی", "sara.k", Some("0910 443 2190"), "حاضر", 158.75, 7.1, 8.0, None, None, 0.0),
        ("EMP-027", "کیان", "حسینی", "kian.h", None, "خارج‌شده", 104.5, 4.4, 0.0, None, None, 0.0),
    ];
    // رمز پیش‌فرض پرسنل نمونه: 123456 (در اولین ورود حتماً تغییر)
    let default_hash = auth::hash_password("123456").unwrap_or_else(|_| "123456".into());
    for (i, (id, name, family, username, phone, status, hours, today, overtime, hourly, leave_limit, leave_taken)) in rows.iter().enumerate() {
        let initials = name.chars().next().unwrap_or('?').to_string();
        let color = PALETTE[i % PALETTE.len()];
        conn.execute(
            "INSERT INTO profiles (id, username, first_name, last_name, password_hash, role, phone, status,
             month_hours, today_hours, overtime_hours, hourly_rate, leave_limit_minutes, leave_taken_minutes, initials, color)
             VALUES (?1,?2,?3,?4,?5,'employee',?6,?7,?8,?9,?10,?11,?12,?13,?14,?15)",
            params![
                id, username, name, family, default_hash, phone, status,
                hours, today, overtime, hourly, leave_limit.map(|m| m * 60), (leave_taken * 60.0) as i64,
                initials, color
            ],
        )?;
    }
    // دوره نمونه
    conn.execute(
        "INSERT INTO payroll_periods (id, title, starts_on, ends_on) VALUES (?1,'آبان ۱۴۰۵','2026-10-23','2026-11-21')",
        params![uuid::Uuid::new_v4().to_string()],
    )?;
    Ok(())
}

// ---------- خواندن ----------

pub fn load_dashboard(conn: &Connection) -> SqlResult<DashboardDto> {
    let employees = list_employees(conn)?;
    let settings = get_settings(conn)?;
    let total = employees.len() as i64;
    let present = employees.iter().filter(|e| e.status == "حاضر").count() as i64;
    let worked: f64 = employees.iter().map(|e| e.hours).sum();
    let overtime: f64 = employees.iter().map(|e| e.overtime).sum();
    Ok(DashboardDto {
        employees,
        settings,
        stats: StatsDto { total, present, worked_hours: worked, overtime },
    })
}

pub fn list_employees(conn: &Connection) -> SqlResult<Vec<EmployeeDto>> {
    let mut stmt = conn.prepare(
        "SELECT id, username, first_name, last_name, phone, national_id, status,
                month_hours, today_hours, overtime_hours, hourly_rate,
                leave_limit_minutes, leave_taken_minutes, initials, color,
                totp_enabled, role
         FROM profiles WHERE role='employee' ORDER BY created_at DESC, id",
    )?;
    let rows = stmt.query_map([], |r| {
        let leave_limit_min: Option<i64> = r.get(11)?;
        let leave_taken_min: i64 = r.get(12)?;
        Ok(EmployeeDto {
            id: r.get(0)?,
            name: r.get(2)?,
            family: r.get(3)?,
            username: r.get(1)?,
            phone: r.get(4)?,
            national: r.get(5)?,
            status: r.get(6)?,
            hours: r.get(7)?,
            today: r.get(8)?,
            overtime: r.get(9)?,
            hourly: r.get(10)?,
            leave_limit: leave_limit_min.map(|m| m / 60),
            leave_taken: leave_taken_min as f64 / 60.0,
            initials: r.get(13)?,
            color: r.get(14)?,
            totp_enabled: r.get::<_, i64>(15)? == 1,
            role: r.get(16)?,
        })
    })?;
    let mut out = Vec::new();
    for r in rows {
        out.push(r?);
    }
    Ok(out)
}

pub fn get_settings(conn: &Connection) -> SqlResult<SettingsDto> {
    conn.query_row(
        "SELECT theme, font_family, organization_name, admin_username FROM app_settings WHERE id=1",
        [],
        |r| {
            Ok(SettingsDto {
                theme: r.get(0)?,
                font: r.get(1)?,
                org_name: r.get(2)?,
                admin_username: r.get(3)?,
            })
        },
    )
}

pub fn list_events(conn: &Connection, employee_id: &str, limit: i64) -> SqlResult<Vec<AttendanceEventDto>> {
    let mut stmt = conn.prepare(
        "SELECT id, employee_id, kind, occurred_at, recorded_by, note FROM attendance_events
         WHERE employee_id=?1 ORDER BY occurred_at DESC LIMIT ?2",
    )?;
    let rows = stmt.query_map(params![employee_id, limit], |r| {
        Ok(AttendanceEventDto {
            id: r.get(0)?,
            employee_id: r.get(1)?,
            kind: r.get(2)?,
            occurred_at: r.get(3)?,
            recorded_by: r.get(4)?,
            note: r.get(5)?,
        })
    })?;
    let mut out = Vec::new();
    for r in rows {
        out.push(r?);
    }
    Ok(out)
}

pub fn list_periods(conn: &Connection) -> SqlResult<Vec<PeriodDto>> {
    let mut stmt = conn.prepare(
        "SELECT id, title, starts_on, ends_on FROM payroll_periods ORDER BY starts_on DESC",
    )?;
    let rows = stmt.query_map([], |r| {
        Ok(PeriodDto { id: r.get(0)?, title: r.get(1)?, starts_on: r.get(2)?, ends_on: r.get(3)? })
    })?;
    let mut out = Vec::new();
    for r in rows {
        out.push(r?);
    }
    Ok(out)
}

// ---------- نوشتن ----------

pub fn insert_employee(conn: &Connection, f: &EmployeeForm) -> SqlResult<String> {
    let mut id;
    loop {
        id = format!("EMP-{:03}", rand::random::<u16>() % 899 + 100);
        let exists: i64 = conn.query_row(
            "SELECT COUNT(*) FROM profiles WHERE id=?1",
            params![id],
            |r| r.get(0),
        )?;
        if exists == 0 {
            break;
        }
    }
    let hash = auth::hash_password(&f.password).map_err(|e| rusqlite::Error::InvalidParameterName(e))?;
    let initials = f.name.chars().next().unwrap_or('?').to_string();
    let color = PALETTE[(rand::random::<usize>()) % PALETTE.len()];
    let leave_min = f.leave_limit.map(|h| h * 60);
    conn.execute(
        "INSERT INTO profiles (id, username, first_name, last_name, password_hash, role, phone, national_id,
         hourly_rate, leave_limit_minutes, initials, color)
         VALUES (?1,?2,?3,?4,?5,'employee',?6,?7,?8,?9,?10,?11)",
        params![id, f.username.trim(), f.name.trim(), f.family.trim(), hash,
                nz(&f.phone), nz(&f.national), f.hourly, leave_min, initials, color],
    )?;
    Ok(id)
}

pub fn update_employee(conn: &Connection, id: &str, f: &EmployeeForm) -> SqlResult<()> {
    let initials = f.name.chars().next().unwrap_or('?').to_string();
    let leave_min = f.leave_limit.map(|h| h * 60);
    if f.password.trim().is_empty() {
        conn.execute(
            "UPDATE profiles SET username=?1, first_name=?2, last_name=?3, phone=?4, national_id=?5,
             hourly_rate=?6, leave_limit_minutes=?7, initials=?8 WHERE id=?9",
            params![f.username.trim(), f.name.trim(), f.family.trim(), nz(&f.phone), nz(&f.national),
                    f.hourly, leave_min, initials, id],
        )?;
    } else {
        let hash = auth::hash_password(&f.password).map_err(|e| rusqlite::Error::InvalidParameterName(e))?;
        conn.execute(
            "UPDATE profiles SET username=?1, first_name=?2, last_name=?3, password_hash=?4, phone=?5,
             national_id=?6, hourly_rate=?7, leave_limit_minutes=?8, initials=?9 WHERE id=?10",
            params![f.username.trim(), f.name.trim(), f.family.trim(), hash, nz(&f.phone), nz(&f.national),
                    f.hourly, leave_min, initials, id],
        )?;
    }
    Ok(())
}

pub fn delete_employee(conn: &Connection, id: &str) -> SqlResult<()> {
    conn.execute("DELETE FROM profiles WHERE id=?1 AND role='employee'", params![id])?;
    Ok(())
}

pub fn set_status(conn: &Connection, employee_id: &str, status: &str) -> SqlResult<()> {
    if !["حاضر", "مرخصی", "خارج‌شده"].contains(&status) {
        return Err(rusqlite::Error::InvalidParameterName(
            "status نامعتبر".to_string(),
        ));
    }
    conn.execute(
        "UPDATE profiles SET status=?1 WHERE id=?2",
        params![status, employee_id],
    )?;
    let kind = match status {
        "حاضر" => "check_in",
        "مرخصی" => "leave_start",
        _ => "check_out",
    };
    conn.execute(
        "INSERT INTO attendance_events (id, employee_id, kind) VALUES (?1,?2,?3)",
        params![uuid::Uuid::new_v4().to_string(), employee_id, kind],
    )?;
    Ok(())
}

pub fn update_settings(conn: &Connection, f: &SettingsForm) -> SqlResult<()> {
    conn.execute(
        "UPDATE app_settings SET theme=?1, font_family=?2, organization_name=?3, admin_username=?4,
         updated_at=datetime('now','localtime') WHERE id=1",
        params![f.theme, f.font, f.org_name.trim(), f.admin_username.trim()],
    )?;
    if !f.admin_password.trim().is_empty() {
        let cur: String = conn.query_row(
            "SELECT admin_password_hash FROM app_settings WHERE id=1",
            [],
            |r| r.get(0),
        )?;
        if !auth::verify_password(&f.current_admin_password, &cur) {
            return Err(rusqlite::Error::InvalidParameterName(
                "رمز فعلی مدیر نادرست است".to_string(),
            ));
        }
        let h = auth::hash_password(&f.admin_password).map_err(|e| rusqlite::Error::InvalidParameterName(e))?;
        conn.execute(
            "UPDATE app_settings SET admin_password_hash=?1 WHERE id=1",
            params![h],
        )?;
    }
    Ok(())
}

fn nz(s: &str) -> Option<String> {
    let t = s.trim();
    if t.is_empty() { None } else { Some(t.to_string()) }
}

// ---------- احراز هویت ----------

pub struct AdminRow {
    pub username: String,
    pub hash: String,
}

pub fn get_admin(conn: &Connection) -> SqlResult<AdminRow> {
    conn.query_row(
        "SELECT admin_username, admin_password_hash FROM app_settings WHERE id=1",
        [],
        |r| Ok(AdminRow { username: r.get(0)?, hash: r.get(1)? }),
    )
}

pub struct EmpAuthRow {
    pub id: String,
    pub hash: String,
    pub totp_secret: Option<String>,
    pub totp_pending: Option<String>,
    pub totp_enabled: bool,
}

pub fn get_employee_auth(conn: &Connection, username: &str) -> SqlResult<Option<EmpAuthRow>> {
    let mut stmt = conn.prepare(
        "SELECT id, password_hash, totp_secret, totp_pending, totp_enabled FROM profiles
         WHERE (username=?1 OR id=?1) AND role='employee' LIMIT 1",
    )?;
    let mut rows = stmt.query_map(params![username.trim()], |r| {
        Ok(EmpAuthRow {
            id: r.get(0)?,
            hash: r.get(1)?,
            totp_secret: r.get(2)?,
            totp_pending: r.get(3)?,
            totp_enabled: r.get::<_, i64>(4)? == 1,
        })
    })?;
    Ok(rows.next().transpose()?)
}

// ---------- TOTP ----------

pub fn start_enrollment(conn: &Connection, employee_id: &str) -> SqlResult<EnrollmentDto> {
    let (id, username, existing_secret): (String, String, Option<String>) = conn.query_row(
        "SELECT id, username, totp_secret FROM profiles WHERE id=?1 OR username=?1 LIMIT 1",
        params![employee_id.trim()],
        |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
    )?;
    let secret = match existing_secret {
        Some(s) if !s.trim().is_empty() => s,
        _ => {
            let s = auth::generate_secret();
            conn.execute(
                "UPDATE profiles SET totp_pending=?1 WHERE id=?2",
                params![s.clone(), id],
            )?;
            s
        }
    };
    let uri = auth::otpauth_uri(&username, &secret);
    let qr = qrcode::QrCode::new(uri.as_bytes())
        .map(|c| c.render::<qrcode::render::svg::Color>().min_dimensions(16, 16).build())
        .unwrap_or_default();
    Ok(EnrollmentDto { otpauth_uri: uri, secret, qr_svg: qr })
}

pub fn confirm_enrollment(conn: &Connection, employee_id: &str, code: &str) -> SqlResult<bool> {
    let (id, pending, secret): (String, Option<String>, Option<String>) = conn.query_row(
        "SELECT id, totp_pending, totp_secret FROM profiles WHERE id=?1 OR username=?1 LIMIT 1",
        params![employee_id.trim()],
        |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
    )?;
    let candidate = pending.or(secret);
    let Some(sec) = candidate else { return Ok(false); };
    if !auth::verify_totp(&sec, code) {
        return Ok(false);
    }
    conn.execute(
        "UPDATE profiles SET totp_secret=?1, totp_pending=NULL, totp_enabled=1 WHERE id=?2",
        params![sec, id],
    )?;
    Ok(true)
}

pub fn activate_pending_totp(conn: &Connection, id: &str) -> SqlResult<()> {
    conn.execute(
        "UPDATE profiles SET totp_secret=totp_pending, totp_pending=NULL, totp_enabled=1 WHERE id=?1",
        params![id],
    )?;
    Ok(())
}

pub fn reset_enrollment(conn: &Connection, employee_id: &str) -> SqlResult<()> {
    conn.execute(
        "UPDATE profiles SET totp_secret=NULL, totp_pending=NULL, totp_enabled=0 WHERE id=?1",
        params![employee_id],
    )?;
    Ok(())
}

pub fn add_period(conn: &Connection, title: &str, starts: &str, ends: &str) -> SqlResult<()> {
    conn.execute(
        "INSERT INTO payroll_periods (id, title, starts_on, ends_on) VALUES (?1,?2,?3,?4)",
        params![uuid::Uuid::new_v4().to_string(), title.trim(), starts, ends],
    )?;
    Ok(())
}

pub fn export_csv(conn: &Connection) -> SqlResult<String> {
    let emps = list_employees(conn)?;
    let mut lines = vec![
        "نام,نام خانوادگی,نام کاربری,کد ملی,کد پرسنلی,شماره همراه,وضعیت,ساعت کارکرد,اضافه‌کاری,دستمزد ساعتی (تومان)"
            .to_string(),
    ];
    for e in &emps {
        let row = [
            e.name.clone(),
            e.family.clone(),
            e.username.clone(),
            e.national.clone().unwrap_or_default(),
            e.id.clone(),
            e.phone.clone().unwrap_or_default(),
            e.status.clone(),
            e.hours.to_string(),
            e.overtime.to_string(),
            e.hourly.map(|h| h.to_string()).unwrap_or_default(),
        ]
        .iter()
        .map(|x| format!("\"{}\"", x.replace('"', "\"\"")))
        .collect::<Vec<_>>()
        .join(",");
        lines.push(row);
    }
    Ok("\u{FEFF}".to_owned() + &lines.join("\r\n"))
}
