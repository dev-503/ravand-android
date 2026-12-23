<?php
/**
 * تنظیمات بهینه‌شده بک‌اند رَوَند (Ravand API v2.1)
 * بهینه‌شده برای MySQL روی هاست اشتراکی (کمترین مصرف RAM/CPU و حجم دیتابیس)
 * و پشتیبانی کامل از SQLite برای تست یا نصب سریع بدون دیتابیس
 */

// حالت دیتابیس: 'mysql' (توصیه‌شده برای پروداکشن) یا 'sqlite' (نصب سریع / تست)
$envDb = getenv('RAVAND_DB_DRIVER');
define('DB_DRIVER', $envDb ? $envDb : 'sqlite');

// نسخه اسکیما — فقط هنگام تغییر این مقدار، مهاجرت خودکار یک‌بار اجرا می‌شود
define('SCHEMA_VERSION', '2.1.0');

// مسیر فایل SQLite (در حالت sqlite)
define('SQLITE_PATH', getenv('RAVAND_SQLITE_PATH') ?: (__DIR__ . '/data/ravand.db'));

// تنظیمات MySQL (هنگام قرار دادن DB_DRIVER روی 'mysql')
define('MYSQL_HOST', getenv('RAVAND_MYSQL_HOST') ?: 'localhost');
define('MYSQL_PORT', (int)(getenv('RAVAND_MYSQL_PORT') ?: 3306));
define('MYSQL_DB',   getenv('RAVAND_MYSQL_DB')   ?: 'ravand_db');
define('MYSQL_USER', getenv('RAVAND_MYSQL_USER') ?: 'root');
define('MYSQL_PASS', getenv('RAVAND_MYSQL_PASS') ?: '');

// مسیر ذخیره تصاویر مرجع چهره و سلفی‌های تردد (روی دیسک، نه داخل دیتابیس!)
define('FACES_DIR', __DIR__ . '/uploads/faces');
define('SELFIES_DIR', __DIR__ . '/uploads/selfies');

// محدودیت حجم فایل برای جلوگیری از پر شدن هاست
define('MAX_SELFIE_BYTES', 180 * 1024);   // حداکثر 180KB برای هر سلفی تردد
define('MAX_FACE_BYTES',   400 * 1024);   // حداکثر 400KB برای عکس مرجع چهره
define('SELFIE_RETENTION_DAYS', 60);      // نگهداری فایل سلفی‌ها تا ۶۰ روز
define('AUDIT_RETENTION_DAYS', 180);      // نگهداری لاگ امنیتی تا ۶ ماه
define('TOKEN_TTL_DAYS', 90);             // انقضای توکن‌های غیرفعال پس از ۹۰ روز

date_default_timezone_set('Asia/Tehran');

header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type, Authorization, X-Requested-With');

if (isset($_SERVER['REQUEST_METHOD']) && $_SERVER['REQUEST_METHOD'] === 'OPTIONS') {
    http_response_code(204);
    exit;
}

// ساخت پوشه‌های ضروری فقط در صورت عدم وجود
if (!is_dir(__DIR__ . '/data')) @mkdir(__DIR__ . '/data', 0755, true);
if (!is_dir(FACES_DIR)) @mkdir(FACES_DIR, 0755, true);
if (!is_dir(SELFIES_DIR)) @mkdir(SELFIES_DIR, 0755, true);
