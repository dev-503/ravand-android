#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
// رَوَند (Ravand) — سامانه حضور و غیاب ویندوز
// Rust + Tauri + SQLite محلی + ورود پرسنل با Google Authenticator (TOTP)

use ravand_core::db;
use std::sync::Mutex;

mod commands;

use commands::AppDb;

fn main() {
    let conn = db::open().expect("باز کردن دیتابیس رَوَند (ravand.db)");
    tauri::Builder::default()
        .manage(AppDb(Mutex::new(conn)))
        .invoke_handler(tauri::generate_handler![
            commands::get_dashboard,
            commands::admin_login,
            commands::employee_login,
            commands::add_employee,
            commands::update_employee,
            commands::delete_employee,
            commands::set_status,
            commands::employee_record_attendance,
            commands::update_settings,
            commands::export_csv,
            commands::list_events,
            commands::list_periods,
            commands::add_period,
            commands::totp_start_enrollment,
            commands::totp_confirm_enrollment,
            commands::totp_reset,
        ])
        .run(tauri::generate_context!())
        .expect("خطا در اجرای رَوَند");
}
