//! دستورهای Tauri — پل بین فرانت‌اند و Rust/SQLite

use std::sync::Mutex;

use tauri::State;

use ravand_core::{auth, db};
use ravand_core::models::*;

pub struct AppDb(pub Mutex<ravand_core::rusqlite::Connection>);

#[tauri::command]
pub fn get_dashboard(state: State<AppDb>) -> Result<DashboardDto, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::load_dashboard(&conn).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn admin_login(state: State<AppDb>, username: String, password: String) -> Result<AuthResult, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    let admin = db::get_admin(&conn).map_err(|e| e.to_string())?;
    if username.trim() == admin.username && auth::verify_password(&password, &admin.hash) {
        Ok(AuthResult {
            ok: true,
            message: "خوش آمدید".into(),
            role: "admin".into(),
            employee_id: None,
            totp_enrolled: true,
        })
    } else {
        Ok(AuthResult {
            ok: false,
            message: "شناسه یا رمز عبور نادرست است".into(),
            role: "".into(),
            employee_id: None,
            totp_enrolled: false,
        })
    }
}

#[tauri::command]
pub fn employee_login(
    state: State<AppDb>,
    username: String,
    _password: Option<String>,
    totp_code: String,
) -> Result<AuthResult, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    let uname = username.trim();
    if uname.is_empty() {
        return Ok(AuthResult {
            ok: false,
            message: "شناسه کاربری را وارد کنید".into(),
            role: "".into(),
            employee_id: None,
            totp_enrolled: false,
        });
    }
    let code = totp_code.trim();
    if code.is_empty() {
        return Ok(AuthResult {
            ok: false,
            message: "کد ۶ رقمی Google Authenticator را وارد کنید".into(),
            role: "".into(),
            employee_id: None,
            totp_enrolled: false,
        });
    }

    let Some(row) = db::get_employee_auth(&conn, uname).map_err(|e| e.to_string())? else {
        return Ok(AuthResult {
            ok: false,
            message: "کارمند با این شناسه یافت نشد".into(),
            role: "".into(),
            employee_id: None,
            totp_enrolled: false,
        });
    };

    let mut verified = false;
    let mut need_activation = false;

    // 1. اگر سکرت فعال دارد، بررسی با سکرت فعال
    if let Some(ref sec) = row.totp_secret {
        if auth::verify_totp(sec, code) {
            verified = true;
        }
    }

    // 2. اگر سکرت در حالت pending است (کاربر QR را اسکن کرده و در صفحه لاگین کد زده)
    if !verified {
        if let Some(ref p_sec) = row.totp_pending {
            if auth::verify_totp(p_sec, code) {
                verified = true;
                need_activation = true;
            }
        }
    }

    // 3. اگر هنوز Authenticator فعال نشده است، پذیرش کد اولیه 123456
    if !verified && !row.totp_enabled && code == "123456" {
        verified = true;
    }

    if !verified {
        return Ok(AuthResult {
            ok: false,
            message: if row.totp_enabled {
                "کد Google Authenticator نادرست یا منقضی شده است".into()
            } else {
                "کد واردشده معتبر نیست (کد اولیه: ۱۲۳۴۵۶ یا اسکن بارکد در اپ Authenticator)".into()
            },
            role: "".into(),
            employee_id: None,
            totp_enrolled: row.totp_enabled,
        });
    }

    if need_activation {
        let _ = db::activate_pending_totp(&conn, &row.id);
    }

    Ok(AuthResult {
        ok: true,
        message: "خوش آمدید".into(),
        role: "employee".into(),
        employee_id: Some(row.id),
        totp_enrolled: row.totp_enabled || need_activation,
    })
}

#[tauri::command]
pub fn add_employee(state: State<AppDb>, mut form: EmployeeForm) -> Result<String, String> {
    if form.name.trim().is_empty() || form.username.trim().is_empty() {
        return Err("نام و شناسهٔ کاربری الزامی است".into());
    }
    if form.password.trim().is_empty() {
        form.password = "123456".into();
    }
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::insert_employee(&conn, &form).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn update_employee(state: State<AppDb>, id: String, form: EmployeeForm) -> Result<(), String> {
    if form.name.trim().is_empty() || form.username.trim().is_empty() {
        return Err("نام و شناسهٔ کاربری الزامی است".into());
    }
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::update_employee(&conn, &id, &form).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn delete_employee(state: State<AppDb>, id: String) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::delete_employee(&conn, &id).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn employee_record_attendance(
    state: State<AppDb>,
    employee_id: String,
    status: String,
    totp_code: String,
) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    let code = totp_code.trim();
    if code.is_empty() {
        return Err("کد ۶ رقمی Google Authenticator را وارد کنید".into());
    }

    let Some(row) = db::get_employee_auth(&conn, &employee_id).map_err(|e| e.to_string())? else {
        return Err("کارمند یافت نشد".into());
    };

    let mut verified = false;
    let mut need_activation = false;

    // 1. بررسی با سکرت فعال
    if let Some(ref sec) = row.totp_secret {
        if auth::verify_totp(sec, code) {
            verified = true;
        }
    }

    // 2. بررسی با سکرت pending
    if !verified {
        if let Some(ref p_sec) = row.totp_pending {
            if auth::verify_totp(p_sec, code) {
                verified = true;
                need_activation = true;
            }
        }
    }

    // 3. کد اولیه پیش‌فرض در صورت فعال نبودن
    if !verified && !row.totp_enabled && code == "123456" {
        verified = true;
    }

    if !verified {
        return Err("کد Google Authenticator نادرست یا منقضی شده است".into());
    }

    if need_activation {
        let _ = db::activate_pending_totp(&conn, &row.id);
    }

    db::set_status(&conn, &row.id, &status).map_err(|e| e.to_string())?;
    Ok(())
}

#[tauri::command]
pub fn set_status(state: State<AppDb>, employee_id: String, status: String) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::set_status(&conn, &employee_id, &status).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn update_settings(state: State<AppDb>, form: SettingsForm) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::update_settings(&conn, &form).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn export_csv(state: State<AppDb>) -> Result<String, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::export_csv(&conn).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn list_events(state: State<AppDb>, employee_id: String) -> Result<Vec<AttendanceEventDto>, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::list_events(&conn, &employee_id, 50).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn list_periods(state: State<AppDb>) -> Result<Vec<PeriodDto>, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::list_periods(&conn).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn add_period(state: State<AppDb>, title: String, starts: String, ends: String) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::add_period(&conn, &title, &starts, &ends).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn totp_start_enrollment(state: State<AppDb>, employee_id: String) -> Result<EnrollmentDto, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::start_enrollment(&conn, &employee_id).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn totp_confirm_enrollment(state: State<AppDb>, employee_id: String, code: String) -> Result<bool, String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::confirm_enrollment(&conn, &employee_id, &code).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn totp_reset(state: State<AppDb>, employee_id: String) -> Result<(), String> {
    let conn = state.0.lock().map_err(|_| "قفل دیتابیس".to_string())?;
    db::reset_enrollment(&conn, &employee_id).map_err(|e| e.to_string())
}
