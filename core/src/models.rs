use serde::{Deserialize, Serialize};

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct EmployeeDto {
    pub id: String,
    pub name: String,
    pub family: String,
    pub username: String,
    pub phone: Option<String>,
    pub national: Option<String>,
    pub status: String, // حاضر | مرخصی | خارج‌شده
    pub hours: f64,
    pub today: f64,
    pub overtime: f64,
    pub hourly: Option<i64>,
    pub leave_limit: Option<i64>, // ساعت
    pub leave_taken: f64,
    pub initials: String,
    pub color: String,
    pub totp_enabled: bool,
    pub role: String,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct SettingsDto {
    pub theme: String,
    pub font: String,
    pub org_name: String,
    pub admin_username: String,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct AttendanceEventDto {
    pub id: String,
    pub employee_id: String,
    pub kind: String,
    pub occurred_at: String,
    pub recorded_by: Option<String>,
    pub note: Option<String>,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct PeriodDto {
    pub id: String,
    pub title: String,
    pub starts_on: String,
    pub ends_on: String,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct AuthResult {
    pub ok: bool,
    pub message: String,
    pub role: String, // admin | employee | ""
    pub employee_id: Option<String>,
    pub totp_enrolled: bool,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct EnrollmentDto {
    pub otpauth_uri: String,
    pub secret: String, // base32
    pub qr_svg: String,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct EmployeeForm {
    pub name: String,
    pub family: String,
    pub username: String,
    pub password: String,
    pub phone: String,
    pub national: String,
    pub hourly: Option<i64>,
    pub leave_limit: Option<i64>,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct SettingsForm {
    pub theme: String,
    pub font: String,
    pub org_name: String,
    pub admin_username: String,
    pub admin_password: String, // خالی = بدون تغییر
    pub current_admin_password: String, // برای احراز هویت هنگام تغییر رمز
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct DashboardDto {
    pub employees: Vec<EmployeeDto>,
    pub settings: SettingsDto,
    pub stats: StatsDto,
}

#[derive(Clone, Serialize, Deserialize, Debug)]
pub struct StatsDto {
    pub total: i64,
    pub present: i64,
    pub worked_hours: f64,
    pub overtime: f64,
}
