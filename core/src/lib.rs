//! رَوَند (Ravand) — هستهٔ سامانه حضور و غیاب
//! منطق دامنه: احراز هویت (Argon2 + TOTP)، دیتابیس SQLite، مدل‌های داده

pub mod auth;
pub mod db;
pub mod models;

/// برای استفادهٔ لایهٔ Tauri (src-tauri) بدون افزودن وابستگی تکراری
pub use rusqlite;
