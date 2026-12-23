//! احراز هویت: رمز عبور (Argon2) + TOTP سازگار با Google Authenticator
//! پیاده‌سازی TOTP مطابق RFC 6238: HMAC-SHA1، ۶ رقم، قدم ۳۰ ثانیه.

use argon2::{
    password_hash::{rand_core::OsRng, PasswordHash, PasswordHasher, SaltString},
    Argon2, PasswordVerifier,
};
use hmac::{Hmac, Mac};
use sha1::Sha1;

type HmacSha1 = Hmac<Sha1>;

// ---------- Argon2 ----------

pub fn hash_password(plain: &str) -> Result<String, String> {
    let salt = SaltString::generate(&mut OsRng);
    let hash = Argon2::default()
        .hash_password(plain.as_bytes(), &salt)
        .map_err(|e| e.to_string())?;
    Ok(hash.to_string())
}

pub fn verify_password(plain: &str, stored: &str) -> bool {
    let Ok(parsed) = PasswordHash::new(stored) else {
        // ذخیره قدیمی plain (برای سازگاری) — فقط در صورت نبود هش
        return plain == stored;
    };
    Argon2::default()
        .verify_password(plain.as_bytes(), &parsed)
        .is_ok()
}

// ---------- Base32 (RFC 4648) ----------

pub fn b32_encode(bytes: &[u8]) -> String {
    base32::encode(base32::Alphabet::Rfc4648 { padding: false }, bytes)
}

pub fn b32_decode(s: &str) -> Result<Vec<u8>, String> {
    let clean: String = s
        .chars()
        .filter(|c| *c != ' ' && *c != '-' && *c != '\n')
        .collect();
    base32::decode(base32::Alphabet::Rfc4648 { padding: false }, &clean.to_uppercase())
        .ok_or_else(|| "داده‌ی base32 نامعتبر است".to_string())
}

// ---------- TOTP ----------

pub const TOTP_DIGITS: u32 = 6;
pub const TOTP_PERIOD: u64 = 30;
pub const TOTP_ISSUER: &str = "Ravand";

/// تولید secret حاد ۲۰ بایتی
pub fn generate_secret() -> String {
    let mut buf = [0u8; 20];
    {
        use rand::RngCore;
        rand::thread_rng().fill_bytes(&mut buf);
    }
    b32_encode(&buf)
}

pub fn otpauth_uri(username: &str, secret_b32: &str) -> String {
    format!(
        "otpauth://totp/{}:{}?secret={}&issuer={}&digits={}&period={}&algorithm=SHA1",
        urlencoding::encode(TOTP_ISSUER),
        urlencoding::encode(username),
        secret_b32,
        urlencoding::encode(TOTP_ISSUER),
        TOTP_DIGITS,
        TOTP_PERIOD
    )
}

fn hotp(secret_bytes: &[u8], counter: u64, digits: u32) -> u32 {
    let msg = counter.to_be_bytes();
    let mut mac = HmacSha1::new_from_slice(secret_bytes).expect("hmac key");
    mac.update(&msg);
    let res = mac.finalize().into_bytes();
    let offset = (res[19] & 0x0f) as usize;
    let code = ((res[offset] as u32 & 0x7f) << 24)
        | ((res[offset + 1] as u32) << 16)
        | ((res[offset + 2] as u32) << 8)
        | (res[offset + 3] as u32);
    code % 10u32.pow(digits)
}

pub fn totp_code(secret_b32: &str, unix_secs: u64) -> Result<String, String> {
    let bytes = b32_decode(secret_b32)?;
    let counter = unix_secs / TOTP_PERIOD;
    Ok(format!("{:0>width$}", hotp(&bytes, counter, TOTP_DIGITS), width = TOTP_DIGITS as usize))
}

/// بررسی کد با پنجره ±۱ قدم (مقاوم در برابر اختلاف ساعت جزئی)
pub fn verify_totp(secret_b32: &str, code: &str) -> bool {
    let code = code.trim().replace(' ', "");
    if code.len() != 6 || !code.chars().all(|c| c.is_ascii_digit()) {
        return false;
    }
    let bytes = match b32_decode(secret_b32) {
        Ok(b) => b,
        Err(_) => return false,
    };
    let now = chrono::Utc::now().timestamp() as u64;
    let counter = now / TOTP_PERIOD;
    let target: u32 = code.parse().unwrap_or(0);
    for delta in [0i64, -1, 1] {
        let c = (counter as i64 + delta) as u64;
        if hotp(&bytes, c, TOTP_DIGITS) == target {
            return true;
        }
    }
    false
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rfc6238_vector() {
        // بردار تست RFC 6238 برای SHA1:
        // secret="12345678901234567890", T=59 -> 94287082 (۸ رقم)
        // اینجا ۶ رقم آخر را بررسی می‌کنیم.
        let secret = b32_encode(b"12345678901234567890");
        let bytes = b32_decode(&secret).unwrap();
        let c = 59u64 / 30;
        let code6 = hotp(&bytes, c, 6);
        // 94287082 % 10^6 = 287082
        assert_eq!(code6, 287082);
    }
}
