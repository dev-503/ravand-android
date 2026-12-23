<?php
/**
 * اتصال سبک و بهینه MySQL / SQLite با:
 * - اجرای مهاجرت فقط یک‌بار (بدون اجرای DDL در هر درخواست)
 * - نوع‌داده فشرده و ایندکس‌های ترکیبی (Covering Indexes)
 * - موتور InnoDB با utf8mb4_unicode_ci برای MySQL
 */

require_once __DIR__ . '/config.php';
require_once __DIR__ . '/helpers.php';

function schema_lock_file(): string {
    $key = DB_DRIVER === 'mysql'
        ? md5(MYSQL_HOST . ':' . MYSQL_DB . ':' . SCHEMA_VERSION)
        : md5(SQLITE_PATH . ':' . SCHEMA_VERSION);
    return __DIR__ . '/data/.schema_' . $key . '.ok';
}

function get_db(): PDO {
    static $pdo = null;
    if ($pdo !== null) {
        return $pdo;
    }

    if (DB_DRIVER === 'mysql') {
        $dsn = 'mysql:host=' . MYSQL_HOST . ';port=' . MYSQL_PORT . ';dbname=' . MYSQL_DB . ';charset=utf8mb4';
        $pdo = new PDO($dsn, MYSQL_USER, MYSQL_PASS, [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
            PDO::ATTR_EMULATE_PREPARES => false,
            PDO::ATTR_PERSISTENT => false, // ایمن برای محدودیت اتصال هاست اشتراکی
        ]);
    } else {
        $pdo = new PDO('sqlite:' . SQLITE_PATH, null, null, [
            PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
            PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        ]);
        $pdo->exec('PRAGMA journal_mode=WAL;');
        $pdo->exec('PRAGMA synchronous=NORMAL;');
        $pdo->exec('PRAGMA foreign_keys=ON;');
    }

    // مهاجرت و seed فقط یک‌بار پس از نصب یا تغییر نسخه اسکیما اجرا می‌شود
    $lock = schema_lock_file();
    if (!is_file($lock)) {
        migrate_db($pdo);
        seed_db($pdo);
        @file_put_contents($lock, date('c'));
    }

    return $pdo;
}

function migrate_db(PDO $pdo): void {
    if (DB_DRIVER === 'mysql') {
        $queries = [
            "CREATE TABLE IF NOT EXISTS profiles (
                id CHAR(36) PRIMARY KEY,
                username VARCHAR(64) NOT NULL,
                first_name VARCHAR(80) NOT NULL,
                last_name VARCHAR(80) NOT NULL DEFAULT '',
                password_hash VARCHAR(255) NOT NULL,
                role ENUM('admin','employee') NOT NULL DEFAULT 'employee',
                phone VARCHAR(20) NULL,
                national_id VARCHAR(20) NULL,
                hourly_rate INT UNSIGNED NOT NULL DEFAULT 0,
                leave_limit_hours SMALLINT UNSIGNED NOT NULL DEFAULT 24,
                status VARCHAR(20) NOT NULL DEFAULT 'خارج‌شده',
                initials VARCHAR(8) NOT NULL DEFAULT '',
                color CHAR(7) NOT NULL DEFAULT '#DFF3EB',
                pair_token CHAR(32) NULL,
                device_id VARCHAR(64) NULL,
                device_name VARCHAR(80) NULL,
                paired_at DATETIME NULL,
                face_image VARCHAR(80) NULL,
                face_descriptor TEXT NULL,
                is_active TINYINT(1) UNSIGNED NOT NULL DEFAULT 1,
                created_at DATETIME NOT NULL,
                UNIQUE KEY uq_profiles_username (username),
                KEY idx_profiles_role_active (role, is_active),
                KEY idx_profiles_pair (pair_token)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS api_tokens (
                token CHAR(56) PRIMARY KEY,
                user_id CHAR(36) NOT NULL,
                role ENUM('admin','employee') NOT NULL,
                device_name VARCHAR(80) NULL,
                created_at DATETIME NOT NULL,
                last_used_at DATETIME NULL,
                KEY idx_tokens_user (user_id),
                KEY idx_tokens_last_used (last_used_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS office_networks (
                id CHAR(36) PRIMARY KEY,
                label VARCHAR(80) NOT NULL,
                ssid VARCHAR(64) NOT NULL DEFAULT '',
                bssid CHAR(17) NOT NULL DEFAULT '',
                created_at DATETIME NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS attendance_events (
                id CHAR(36) PRIMARY KEY,
                employee_id CHAR(36) NOT NULL,
                kind ENUM('check_in','check_out','leave','leave_start','mission','auto_checkout') NOT NULL,
                occurred_at DATETIME NOT NULL,
                recorded_by CHAR(36) NULL,
                source VARCHAR(24) NOT NULL DEFAULT 'admin',
                wifi_ssid VARCHAR(64) NULL,
                wifi_bssid CHAR(17) NULL,
                face_verified TINYINT(1) UNSIGNED NOT NULL DEFAULT 0,
                face_score FLOAT UNSIGNED NOT NULL DEFAULT 0,
                selfie_image VARCHAR(80) NULL,
                note VARCHAR(255) NULL,
                KEY idx_att_range (occurred_at, employee_id, kind),
                KEY idx_att_emp_time (employee_id, occurred_at, kind)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS leave_requests (
                id CHAR(36) PRIMARY KEY,
                employee_id CHAR(36) NOT NULL,
                leave_date DATE NOT NULL,
                reason VARCHAR(255) NULL,
                status ENUM('pending','approved','rejected') NOT NULL DEFAULT 'pending',
                admin_note VARCHAR(255) NULL,
                decided_at DATETIME NULL,
                decided_by VARCHAR(36) NULL,
                created_at DATETIME NOT NULL,
                KEY idx_leave_emp_date (employee_id, leave_date, status),
                KEY idx_leave_status (status, created_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS payroll_periods (
                id CHAR(36) PRIMARY KEY,
                title VARCHAR(80) NOT NULL,
                starts_on DATE NOT NULL,
                ends_on DATE NOT NULL,
                created_at DATETIME NOT NULL,
                KEY idx_periods_starts (starts_on)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS audit_logs (
                id CHAR(36) PRIMARY KEY,
                actor_id VARCHAR(36) NOT NULL,
                action VARCHAR(48) NOT NULL,
                target_id VARCHAR(36) NULL,
                details VARCHAR(255) NULL,
                created_at DATETIME NOT NULL,
                KEY idx_audit_time (created_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS login_attempts (
                ip VARCHAR(45) NOT NULL,
                attempted_at INT UNSIGNED NOT NULL,
                KEY idx_login_ip_time (ip, attempted_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",

            "CREATE TABLE IF NOT EXISTS app_settings (
                id TINYINT UNSIGNED PRIMARY KEY,
                org_name VARCHAR(80) NOT NULL DEFAULT 'نوآوران فردا',
                work_hours_per_day FLOAT UNSIGNED NOT NULL DEFAULT 8.0,
                shift_start CHAR(5) NOT NULL DEFAULT '09:00',
                grace_minutes TINYINT UNSIGNED NOT NULL DEFAULT 15,
                overtime_multiplier FLOAT UNSIGNED NOT NULL DEFAULT 1.4,
                theme VARCHAR(16) NOT NULL DEFAULT 'mint',
                font VARCHAR(16) NOT NULL DEFAULT 'arad',
                admin_username VARCHAR(64) NOT NULL DEFAULT 'admin',
                admin_password_hash VARCHAR(255) NOT NULL,
                face_match_threshold FLOAT UNSIGNED NOT NULL DEFAULT 0.65
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci",
        ];
        foreach ($queries as $q) {
            $pdo->exec($q);
        }
        return;
    }

    // اسکیمای SQLite (سازگار برای تست و نصب سریع)
    $queries = [
        "CREATE TABLE IF NOT EXISTS profiles (
            id TEXT PRIMARY KEY,
            username VARCHAR(64) NOT NULL UNIQUE,
            first_name VARCHAR(80) NOT NULL,
            last_name VARCHAR(80) NOT NULL DEFAULT '',
            password_hash TEXT NOT NULL,
            role VARCHAR(20) NOT NULL DEFAULT 'employee',
            phone VARCHAR(20),
            national_id VARCHAR(20),
            hourly_rate INTEGER DEFAULT 0,
            leave_limit_hours INTEGER DEFAULT 24,
            status VARCHAR(20) NOT NULL DEFAULT 'خارج‌شده',
            initials VARCHAR(8) NOT NULL DEFAULT '',
            color VARCHAR(7) NOT NULL DEFAULT '#DFF3EB',
            pair_token VARCHAR(64),
            device_id VARCHAR(64),
            device_name VARCHAR(80),
            paired_at VARCHAR(32),
            face_image VARCHAR(80),
            face_descriptor TEXT,
            is_active INTEGER NOT NULL DEFAULT 1,
            created_at VARCHAR(32) NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS api_tokens (
            token VARCHAR(64) PRIMARY KEY,
            user_id VARCHAR(36) NOT NULL,
            role VARCHAR(20) NOT NULL,
            device_name VARCHAR(80),
            created_at VARCHAR(32) NOT NULL,
            last_used_at VARCHAR(32)
        )",
        "CREATE TABLE IF NOT EXISTS office_networks (
            id TEXT PRIMARY KEY,
            label VARCHAR(80) NOT NULL,
            ssid VARCHAR(64) DEFAULT '',
            bssid VARCHAR(17) DEFAULT '',
            created_at VARCHAR(32) NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS attendance_events (
            id TEXT PRIMARY KEY,
            employee_id VARCHAR(36) NOT NULL,
            kind VARCHAR(24) NOT NULL,
            occurred_at VARCHAR(32) NOT NULL,
            recorded_by VARCHAR(36),
            source VARCHAR(24) NOT NULL DEFAULT 'admin',
            wifi_ssid VARCHAR(64),
            wifi_bssid VARCHAR(17),
            face_verified INTEGER NOT NULL DEFAULT 0,
            face_score REAL DEFAULT 0,
            selfie_image VARCHAR(80),
            note VARCHAR(255)
        )",
        "CREATE TABLE IF NOT EXISTS leave_requests (
            id TEXT PRIMARY KEY,
            employee_id VARCHAR(36) NOT NULL,
            leave_date VARCHAR(10) NOT NULL,
            reason VARCHAR(255),
            status VARCHAR(16) NOT NULL DEFAULT 'pending',
            admin_note VARCHAR(255),
            decided_at VARCHAR(32),
            decided_by VARCHAR(36),
            created_at VARCHAR(32) NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS payroll_periods (
            id TEXT PRIMARY KEY,
            title VARCHAR(80) NOT NULL,
            starts_on VARCHAR(10) NOT NULL,
            ends_on VARCHAR(10) NOT NULL,
            created_at VARCHAR(32) NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS audit_logs (
            id TEXT PRIMARY KEY,
            actor_id VARCHAR(36) NOT NULL,
            action VARCHAR(48) NOT NULL,
            target_id VARCHAR(36),
            details VARCHAR(255),
            created_at VARCHAR(32) NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS login_attempts (
            ip VARCHAR(45) NOT NULL,
            attempted_at INTEGER NOT NULL
        )",
        "CREATE TABLE IF NOT EXISTS app_settings (
            id INTEGER PRIMARY KEY,
            org_name VARCHAR(80) NOT NULL DEFAULT 'نوآوران فردا',
            work_hours_per_day REAL NOT NULL DEFAULT 8.0,
            shift_start VARCHAR(5) NOT NULL DEFAULT '09:00',
            grace_minutes INTEGER NOT NULL DEFAULT 15,
            overtime_multiplier REAL NOT NULL DEFAULT 1.4,
            theme VARCHAR(16) NOT NULL DEFAULT 'mint',
            font VARCHAR(16) NOT NULL DEFAULT 'arad',
            admin_username VARCHAR(64) NOT NULL DEFAULT 'admin',
            admin_password_hash TEXT NOT NULL,
            face_match_threshold REAL NOT NULL DEFAULT 0.65
        )",
    ];
    foreach ($queries as $q) {
        $pdo->exec($q);
    }
    foreach ([
        'CREATE INDEX IF NOT EXISTS idx_att_range ON attendance_events(occurred_at, employee_id, kind)',
        'CREATE INDEX IF NOT EXISTS idx_att_emp_time ON attendance_events(employee_id, occurred_at, kind)',
        'CREATE INDEX IF NOT EXISTS idx_leave_emp_date ON leave_requests(employee_id, leave_date, status)',
        'CREATE INDEX IF NOT EXISTS idx_profiles_pair ON profiles(pair_token)',
        'CREATE INDEX IF NOT EXISTS idx_tokens_user ON api_tokens(user_id)',
        'CREATE INDEX IF NOT EXISTS idx_audit_time ON audit_logs(created_at)',
        'CREATE INDEX IF NOT EXISTS idx_login_ip_time ON login_attempts(ip, attempted_at)',
    ] as $idx) {
        try { $pdo->exec($idx); } catch (Throwable $e) {}
    }
}

function seed_db(PDO $pdo): void {
    $count = (int)$pdo->query('SELECT COUNT(*) FROM app_settings')->fetchColumn();
    if ($count === 0) {
        $adminHash = password_hash('admin', PASSWORD_DEFAULT);
        $stmt = $pdo->prepare(
            'INSERT INTO app_settings (id, org_name, work_hours_per_day, shift_start, grace_minutes, overtime_multiplier, theme, font, admin_username, admin_password_hash, face_match_threshold)
             VALUES (1, ?, 8.0, ?, 15, 1.4, ?, ?, ?, ?, 0.65)'
        );
        $stmt->execute(['نوآوران فردا', '09:00', 'mint', 'arad', 'admin', $adminHash]);
    }

    $pCount = (int)$pdo->query('SELECT COUNT(*) FROM payroll_periods')->fetchColumn();
    if ($pCount === 0) {
        $stmt = $pdo->prepare('INSERT INTO payroll_periods (id, title, starts_on, ends_on, created_at) VALUES (?, ?, ?, ?, ?)');
        $stmt->execute([gen_uuid(), 'دوره جاری (' . date('Y/m') . ')', date('Y-m-01'), date('Y-m-t'), date('Y-m-d H:i:s')]);
    }
}
