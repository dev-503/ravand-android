# رَوَند — Ravand

سامانهٔ حضور و غیاب دسکتاپ ویندوز — **Rust + Tauri + SQLite** با ورود پرسنل از طریق **Google Authenticator (TOTP)**.

بازنویسی کامل پروژه Next.js اصلی (`ariankrb123/Attendance`) به یک اپ بومی ویندوز:

| ویژگی | توضیح |
|---|---|
| 🦀 بک‌اند | Rust (Tauri 2) — workspace: `ravand-core` + `src-tauri` |
| 🧰 بیلد | `cargo tauri build` (بدون Node) — همان ساختار آزمودهٔ پروژه پیمان |
| 🌉 پل فرانت | `withGlobalTauri: true` → `window.__TAURI__.core.invoke` بدون bundler |
| 🗄 دیتابیس | SQLite محلی (`ravand.db`) کنار فایل exe |
| 🔐 رمزها | Argon2id — هیچ رمزی به‌صورت متن ساده ذخیره نمی‌شود |
| 📱 ورود پرسنل | TOTP سازگار با Google Authenticator (RFC 6238، SHA1، ۶ رقم، ۳۰ ثانیه) |
| 🖥 رابط | فارسی/راست‌چین، ۵ تم رنگی، ۲ فونت (وزیرمتن/آراد) |
| 📊 گزارش | خروجی CSV سازگار با Excel |
| 🇮🇷 داده نمونه | ۵ کارمند + ۱ دورهٔ حقوق (مشابه نسخهٔ اصلی) |

## ساختار پروژه

```
ravand/
├── build.bat              ← اجرای بیلد (همین را اجرا کن)
├── dev.bat                ← اجرای حالت توسعه (cargo tauri dev)
├── Cargo.toml             ← workspace ریشه
├── core/                  ← کتابخانهٔ منطق دامنه (ravand-core)
│   ├── Cargo.toml
│   └── src/
│       ├── lib.rs
│       ├── auth.rs        ← Argon2 + TOTP (RFC 6238)
│       ├── db.rs          ← لایه SQLite + migration + seed
│       └── models.rs      ← ساختارهای داده
├── src-tauri/             ← اپ Tauri (کریت مستقل)
│   ├── Cargo.toml
│   ├── build.rs           ← آیکن صریح پنجرهٔ ویندوز
│   ├── tauri.conf.json    ← withGlobalTauri + NSIS
│   ├── installer-hooks.nsh
│   ├── capabilities/
│   ├── icons/
│   └── src/
│       ├── main.rs
│       └── commands.rs    ← دستورهای Tauri (پل فرانت↔بک)
└── ui/                    ← رابط کاربری استاتیک (بدون bundler)
    ├── index.html
    ├── app.js
    └── styles.css / extra.css
```

## بیلد

پیش‌نیازها (بار اول):
1. **Rust**: از https://rustup.rs (همراه MSVC toolchain)

سپس فقط:

```bat
build.bat
```

اسکریپت خودش `tauri-cli` را با cargo نصب می‌کند (بار اول چند دقیقه طول می‌کشد)، تست‌های هسته را اجرا می‌کند و بیلد می‌گیرد. **نیازی به Node.js نیست.**

خروجی‌ها:
- `src-tauri\target\release\ravand.exe` — اجرای مستقیم
- `src-tauri\target\release\bundle\nsis\*.exe` — نصب‌کننده

## اجرا در حالت توسعه

```bat
dev.bat
```

## ورودها (اولین اجرا)

- **مدیر**: `admin` / `admin` ← بعد از ورود از تنظیمات تغییرش بده!
- **پرسنل نمونه**: `arman.r` / `123456` (و بقیه با همین رمز)

## فعال‌سازی Google Authenticator برای پرسنل

1. مدیر وارد پنل می‌شود → جدول کارکنان → منوی `⋯` روی کارمند → **📱 Authenticator**
2. QR نمایش‌داده‌شده را با Google Authenticator اسکن کن (یا secret را دستی وارد کن)
3. کد ۶ رقمی را وارد و تأیید کن → از این پس ورود آن کارمند بدون کد ممکن نیست
4. ریست: دوباره همان مسیر → دکمهٔ «ریست Authenticator»

> نکته: ایمیل گوگل کافی نیست؛ هر کارمند secret اختصاصی خودش را دارد (مطابق سند اصلی پروژه).

## امنیت پیاده‌سازی‌شده

- رمزها با **Argon2id** هش می‌شوند (بدون ذخیرهٔ متن ساده)
- TOTP مطابق **RFC 6238** با پنجرهٔ ±۳۰ ثانیه
- SQL همه‌جا **پارامتری** است (بدون ریسک Injection)
- خروجی HTML در فرانت **escape** می‌شود (`esc()`)
- CSP محدود در `tauri.conf.json` (بدون اسکریپت خارجی)
- تغییر رمز مدیر نیازمند تأیید «رمز فعلی» است
- هدر CSV با BOM تا اکسل فارسی را درست نشان دهد

## نکتهٔ دیتابیس

فایل `ravand.db` کنار `ravand.exe` ساخته می‌شود (در حالت dev در ریشهٔ پروژه).
می‌توانی مسیر دلخواه بدهی با متغیر محیطی:

```bat
set RAVAND_DB_PATH=D:\data\ravand.db
```

پشتیبان‌گیری = کپی همین فایل.
