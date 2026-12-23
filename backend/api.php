<?php
/**
 * API مرکزی رَوَند (Ravand) — نسخه مدیر و نسخه نیرو
 * مسیرها از طریق پارامتر r ارسال می‌شوند: api.php?r=admin/dashboard
 */

require_once __DIR__ . '/config.php';
require_once __DIR__ . '/helpers.php';
require_once __DIR__ . '/db.php';
require_once __DIR__ . '/auth.php';

$method = $_SERVER['REQUEST_METHOD'] ?? 'GET';
$route = trim($_GET['r'] ?? '');
$route = trim($route, '/');

try {
    $pdo = get_db();

    // ---------------------------------------------------------
    // 1. سلامت سرویس
    // ---------------------------------------------------------
    if ($route === '' || $route === 'health') {
        json_ok([
            'app' => 'Ravand API',
            'version' => '2.0.0',
            'server_time' => date('Y-m-d H:i:s'),
            'api_url' => current_api_url(),
        ]);
    }

    // ---------------------------------------------------------
    // 2. نمایش تصویر چهره مرجع یا سلفی (با توکن یا پارامتر)
    // ---------------------------------------------------------
    if ($route === 'media/face' && $method === 'GET') {
        $auth = require_auth($pdo);
        $empId = $_GET['id'] ?? $auth['user_id'];
        if ($auth['role'] !== 'admin' && $empId !== $auth['user_id']) {
            json_err('دسترسی غیرمجاز', 403);
        }
        $stmt = $pdo->prepare('SELECT face_image FROM profiles WHERE id = ?');
        $stmt->execute([$empId]);
        $file = $stmt->fetchColumn();
        if (!$file) json_err('تصویر چهره ثبت نشده است.', 404);
        $path = FACES_DIR . DIRECTORY_SEPARATOR . basename($file);
        if (!is_file($path)) json_err('فایل تصویر یافت نشد.', 404);
        header('Content-Type: image/jpeg');
        readfile($path);
        exit;
    }

    if ($route === 'media/selfie' && $method === 'GET') {
        require_auth($pdo, 'admin');
        $file = basename($_GET['file'] ?? '');
        if ($file === '') json_err('نام فایل ارسال نشده است.', 400);
        $path = SELFIES_DIR . DIRECTORY_SEPARATOR . $file;
        if (!is_file($path)) json_err('تصویر یافت نشد.', 404);
        header('Content-Type: image/jpeg');
        readfile($path);
        exit;
    }

    // ---------------------------------------------------------
    // 3. ورود مدیر (Admin Login) — با محافظت Brute-Force
    // ---------------------------------------------------------
    if ($route === 'admin/login' && $method === 'POST') {
        $ip = $_SERVER['REMOTE_ADDR'] ?? '127.0.0.1';
        check_login_rate_limit($pdo, $ip);

        $body = read_json_body();
        $username = trim($body['username'] ?? '');
        $password = (string)($body['password'] ?? '');

        $settings = $pdo->query('SELECT * FROM app_settings WHERE id = 1')->fetch();
        if (!$settings) json_err('تنظیمات سیستم یافت نشد.', 500);

        if (strcasecmp($username, $settings['admin_username']) !== 0 || !password_verify($password, $settings['admin_password_hash'])) {
            record_failed_login($pdo, $ip);
            json_err('نام کاربری یا رمز عبور مدیر نادرست است.', 401);
        }

        clear_failed_logins($pdo, $ip);
        $token = issue_token($pdo, 'admin', 'admin', $body['device_name'] ?? 'Admin Android');
        log_audit($pdo, 'admin', 'admin_login', 'admin', 'ورود مدیر از IP: ' . $ip);
        json_ok([
            'token' => $token,
            'role' => 'admin',
            'username' => $settings['admin_username'],
            'org_name' => $settings['org_name'],
            'server_time' => date('Y-m-d H:i:s'),
        ]);
    }

    // ---------------------------------------------------------
    // 4. اتصال اولیه نیرو با اسکن QR کد (Employee Pair)
    // ---------------------------------------------------------
    if ($route === 'employee/pair' && $method === 'POST') {
        $body = read_json_body();
        $pairToken = trim($body['pair_token'] ?? '');
        $deviceId = trim($body['device_id'] ?? '');
        $deviceName = trim($body['device_name'] ?? 'Android Phone');

        if ($pairToken === '') {
            json_err('کد QR نامعتبر است.', 400);
        }

        $stmt = $pdo->prepare("SELECT * FROM profiles WHERE pair_token = ? AND role = 'employee' LIMIT 1");
        $stmt->execute([$pairToken]);
        $emp = $stmt->fetch();
        if (!$emp) {
            json_err('کد QR منقضی شده یا نامعتبر است. از مدیر بخواهید کد جدید بسازد.', 404);
        }
        if (isset($emp['is_active']) && (int)$emp['is_active'] === 0) {
            json_err('حساب کاربری شما توسط مدیر غیرفعال شده است.', 403);
        }

        $now = date('Y-m-d H:i:s');
        $upd = $pdo->prepare('UPDATE profiles SET device_id = ?, device_name = ?, paired_at = ? WHERE id = ?');
        $upd->execute([$deviceId ?: gen_uuid(), $deviceName, $now, $emp['id']]);

        $token = issue_token($pdo, $emp['id'], 'employee', $deviceName);

        json_ok([
            'token' => $token,
            'role' => 'employee',
            'employee' => [
                'id' => $emp['id'],
                'name' => $emp['first_name'],
                'family' => $emp['last_name'],
                'username' => $emp['username'],
                'phone' => $emp['phone'],
                'initials' => $emp['initials'],
                'color' => $emp['color'],
                'has_face' => !empty($emp['face_image']) || !empty($emp['face_descriptor']),
            ],
            'server_time' => $now,
        ]);
    }

    // =========================================================
    // مسیرهای اختصاصی مدیر (Admin Routes)
    // =========================================================
    if (strpos($route, 'admin/') === 0) {
        require_auth($pdo, 'admin');
        $sub = substr($route, 6);

        // --- داشبورد مدیر (بهینه‌شده: بدون N+1 Query) ---
        if ($sub === 'dashboard' && $method === 'GET') {
            $settings = $pdo->query('SELECT org_name, work_hours_per_day, shift_start, grace_minutes, overtime_multiplier, theme, font, admin_username, face_match_threshold FROM app_settings WHERE id = 1')->fetch();
            $workHours = (float)($settings['work_hours_per_day'] ?? 8.0);
            $shiftStart = $settings['shift_start'] ?? '09:00';
            $graceMin = (int)($settings['grace_minutes'] ?? 15);
            $monthStart = date('Y-m-01');
            $monthEnd = date('Y-m-t');

            // فقط یک کوئری برای محاسبه آمار کل کارمندان
            $allStats = calculate_all_employee_stats($pdo, $monthStart, $monthEnd, $workHours, $shiftStart, $graceMin);

            // حذف ستون‌های سنگین password_hash و face_descriptor از خروجی لیست
            $empsRaw = $pdo->query(
                "SELECT id, first_name, last_name, username, phone, national_id, hourly_rate, leave_limit_hours,
                        status, initials, color, paired_at, device_name, pair_token, face_image,
                        (CASE WHEN face_descriptor IS NOT NULL AND face_descriptor <> '' THEN 1 ELSE 0 END) AS has_desc,
                        is_active
                 FROM profiles WHERE role = 'employee' ORDER BY created_at DESC"
            )->fetchAll();
            $employees = [];
            $presentCount = 0;
            $totalWorked = 0.0;
            $totalOvertime = 0.0;

            foreach ($empsRaw as $e) {
                $st = $allStats[$e['id']] ?? empty_employee_stats();
                if ($e['status'] === 'حاضر') $presentCount++;
                $totalWorked += $st['worked_hours'];
                $totalOvertime += $st['overtime_hours'];

                $employees[] = [
                    'id' => $e['id'],
                    'name' => $e['first_name'],
                    'family' => $e['last_name'],
                    'username' => $e['username'],
                    'phone' => $e['phone'],
                    'national' => $e['national_id'],
                    'hourly' => (int)$e['hourly_rate'],
                    'leave_limit' => (int)$e['leave_limit_hours'],
                    'status' => $e['status'],
                    'initials' => $e['initials'],
                    'color' => $e['color'],
                    'is_active' => (int)($e['is_active'] ?? 1) === 1,
                    'paired' => !empty($e['paired_at']),
                    'device_name' => $e['device_name'],
                    'pair_token' => $e['pair_token'],
                    'qr_payload' => json_encode([
                        'type' => 'ravand_pair',
                        'api' => current_api_url(),
                        'token' => $e['pair_token'],
                        'name' => trim($e['first_name'] . ' ' . $e['last_name']),
                    ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
                    'has_face' => !empty($e['face_image']) || ((int)$e['has_desc'] === 1),
                    'hours' => $st['worked_hours'],
                    'today' => $st['today_hours'],
                    'overtime' => $st['overtime_hours'],
                    'leave_days' => $st['leave_days'],
                    'mission_days' => $st['mission_days'],
                    'last_check_in' => $st['last_check_in'] ?? null,
                    'last_check_out' => $st['last_check_out'] ?? null,
                ];
            }

            $pendingLeaves = (int)$pdo->query("SELECT COUNT(*) FROM leave_requests WHERE status = 'pending'")->fetchColumn();
            $networksCount = (int)$pdo->query('SELECT COUNT(*) FROM office_networks')->fetchColumn();

            $recentStmt = $pdo->query(
                "SELECT a.*, p.first_name, p.last_name FROM attendance_events a
                 LEFT JOIN profiles p ON p.id = a.employee_id
                 ORDER BY a.occurred_at DESC LIMIT 20"
            );
            $recentEvents = $recentStmt->fetchAll();

            json_ok([
                'stats' => [
                    'total' => count($employees),
                    'present' => $presentCount,
                    'worked_hours' => round($totalWorked, 2),
                    'overtime' => round($totalOvertime, 2),
                    'pending_leaves' => $pendingLeaves,
                    'networks_count' => $networksCount,
                ],
                'settings' => $settings,
                'employees' => $employees,
                'recent_events' => $recentEvents,
                'server_time' => date('Y-m-d H:i:s'),
            ]);
        }

        // --- تعریف نیرو (افزودن کارمند) ---
        if ($sub === 'employees' && $method === 'POST') {
            $b = read_json_body();
            $name = trim($b['name'] ?? '');
            $family = trim($b['family'] ?? '');
            $username = strtolower(trim($b['username'] ?? ''));

            if ($name === '') json_err('نام نیرو الزامی است.');
            if ($username === '') {
                $username = 'emp_' . substr(gen_token(4), 0, 6);
            }

            // بررسی تکراری نبودن نام کاربری
            $chk = $pdo->prepare('SELECT COUNT(*) FROM profiles WHERE username = ?');
            $chk->execute([$username]);
            if ((int)$chk->fetchColumn() > 0) {
                json_err('این شناسه کاربری قبلاً ثبت شده است.');
            }

            $id = 'EMP-' . strtoupper(substr(gen_token(3), 0, 5));
            $pairToken = gen_token(16);
            $initials = first_char($name);
            $count = (int)$pdo->query("SELECT COUNT(*) FROM profiles WHERE role = 'employee'")->fetchColumn();
            $color = pick_color($count);
            $now = date('Y-m-d H:i:s');
            $passHash = password_hash(gen_token(8), PASSWORD_DEFAULT);

            $stmt = $pdo->prepare(
                "INSERT INTO profiles (id, username, first_name, last_name, password_hash, role, phone, national_id,
                 hourly_rate, leave_limit_hours, status, initials, color, pair_token, created_at)
                 VALUES (?, ?, ?, ?, ?, 'employee', ?, ?, ?, ?, 'خارج‌شده', ?, ?, ?, ?)"
            );
            $stmt->execute([
                $id, $username, $name, $family, $passHash,
                trim($b['phone'] ?? ''), trim($b['national'] ?? ''),
                (int)($b['hourly'] ?? 0), (int)($b['leave_limit'] ?? 24),
                $initials, $color, $pairToken, $now,
            ]);

            json_ok([
                'id' => $id,
                'pair_token' => $pairToken,
                'qr_payload' => json_encode([
                    'type' => 'ravand_pair',
                    'api' => current_api_url(),
                    'token' => $pairToken,
                    'name' => trim($name . ' ' . $family),
                ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
            ], 201);
        }

        // --- ویرایش نیرو ---
        if (preg_match('#^employees/([^/]+)$#', $sub, $m) && $method === 'PUT') {
            $id = $m[1];
            $b = read_json_body();
            $name = trim($b['name'] ?? '');
            $family = trim($b['family'] ?? '');
            $username = strtolower(trim($b['username'] ?? ''));
            if ($name === '' || $username === '') json_err('نام و شناسه کاربری الزامی است.');

            $initials = first_char($name);
            $stmt = $pdo->prepare(
                "UPDATE profiles SET first_name=?, last_name=?, username=?, phone=?, national_id=?, hourly_rate=?, leave_limit_hours=?, initials=?
                 WHERE id=? AND role='employee'"
            );
            $stmt->execute([
                $name, $family, $username,
                trim($b['phone'] ?? ''), trim($b['national'] ?? ''),
                (int)($b['hourly'] ?? 0), (int)($b['leave_limit'] ?? 24),
                $initials, $id,
            ]);
            json_ok(['updated' => true]);
        }

        // --- حذف نیرو ---
        if (preg_match('#^employees/([^/]+)$#', $sub, $m) && $method === 'DELETE') {
            $id = $m[1];
            $pdo->prepare('DELETE FROM attendance_events WHERE employee_id = ?')->execute([$id]);
            $pdo->prepare('DELETE FROM leave_requests WHERE employee_id = ?')->execute([$id]);
            $pdo->prepare('DELETE FROM api_tokens WHERE user_id = ?')->execute([$id]);
            $pdo->prepare("DELETE FROM profiles WHERE id = ? AND role = 'employee'")->execute([$id]);
            json_ok(['deleted' => true]);
        }

        // --- غیرفعال یا فعال‌سازی موقت نیرو ---
        if (preg_match('#^employees/([^/]+)/toggle-active$#', $sub, $m) && $method === 'POST') {
            $id = $m[1];
            $stmt = $pdo->prepare("SELECT is_active, first_name, last_name FROM profiles WHERE id = ? AND role = 'employee'");
            $stmt->execute([$id]);
            $emp = $stmt->fetch();
            if (!$emp) json_err('نیرو یافت نشد.', 404);

            $newActive = ((int)$emp['is_active'] === 1) ? 0 : 1;
            $pdo->prepare('UPDATE profiles SET is_active = ? WHERE id = ?')->execute([$newActive, $id]);
            if ($newActive === 0) {
                $pdo->prepare('DELETE FROM api_tokens WHERE user_id = ?')->execute([$id]);
            }
            log_audit($pdo, 'admin', $newActive ? 'activate_employee' : 'suspend_employee', $id, trim($emp['first_name'] . ' ' . $emp['last_name']));
            json_ok(['id' => $id, 'is_active' => $newActive === 1]);
        }

        // --- گزارش لاگ امنیتی تغییرات مدیر (Audit Logs) ---
        if ($sub === 'audit-logs' && $method === 'GET') {
            $limit = max(1, min(200, (int)($_GET['limit'] ?? 50)));
            $rows = $pdo->query("SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT {$limit}")->fetchAll();
            json_ok($rows);
        }

        // --- خروج خودکار شیفت‌های باز مانده از روزهای قبل ---
        if ($sub === 'auto-checkout' && $method === 'POST') {
            $today = date('Y-m-d');
            $emps = $pdo->query("SELECT id, first_name, last_name FROM profiles WHERE role = 'employee'")->fetchAll();
            $closed = 0;
            foreach ($emps as $e) {
                $evStmt = $pdo->prepare('SELECT kind, occurred_at FROM attendance_events WHERE employee_id = ? ORDER BY occurred_at DESC LIMIT 1');
                $evStmt->execute([$e['id']]);
                $last = $evStmt->fetch();
                if ($last && $last['kind'] === 'check_in' && substr($last['occurred_at'], 0, 10) < $today) {
                    $autoTs = substr($last['occurred_at'], 0, 10) . ' 18:00:00';
                    $pdo->prepare(
                        "INSERT INTO attendance_events (id, employee_id, kind, occurred_at, recorded_by, source, note)
                         VALUES (?, ?, 'auto_checkout', ?, 'system', 'auto_checkout', 'خروج خودکار سیستمی — نیازمند بررسی مدیر')"
                    )->execute([gen_uuid(), $e['id'], $autoTs]);
                    $pdo->prepare("UPDATE profiles SET status = 'خارج‌شده' WHERE id = ?")->execute([$e['id']]);
                    $closed++;
                }
            }
            if ($closed > 0) {
                log_audit($pdo, 'admin', 'auto_checkout', null, "بستن خودکار {$closed} شیفت باز مانده");
            }
            json_ok(['closed_count' => $closed]);
        }

        // --- پاک‌سازی و بهینه‌سازی دیتابیس و فضای هاست ---
        if ($sub === 'maintenance' && $method === 'POST') {
            $res = prune_old_data($pdo);
            log_audit($pdo, 'admin', 'maintenance_prune', null, json_encode($res));
            json_ok($res);
        }

        // --- خروجی اکسل / CSV فارسی با BOM (تک‌کوئری بدون N+1) ---
        if ($sub === 'export-csv' && $method === 'GET') {
            $startsOn = trim($_GET['starts_on'] ?? date('Y-m-01'));
            $endsOn = trim($_GET['ends_on'] ?? date('Y-m-t'));
            $settings = $pdo->query('SELECT work_hours_per_day, shift_start, grace_minutes, overtime_multiplier FROM app_settings WHERE id = 1')->fetch();
            $workHours = (float)($settings['work_hours_per_day'] ?? 8.0);
            $shiftStart = $settings['shift_start'] ?? '09:00';
            $graceMin = (int)($settings['grace_minutes'] ?? 15);
            $otMult = (float)($settings['overtime_multiplier'] ?? 1.4);

            $allStats = calculate_all_employee_stats($pdo, $startsOn, $endsOn, $workHours, $shiftStart, $graceMin);
            $emps = $pdo->query("SELECT id, first_name, last_name, username, national_id, hourly_rate FROM profiles WHERE role = 'employee' ORDER BY first_name ASC")->fetchAll();
            $lines = [];
            $lines[] = ['شناسه', 'نام و نام خانوادگی', 'نام کاربری', 'کد ملی', 'روز حضور', 'ساعت عادی', 'ساعت اضافه‌کاری', 'کل کارکرد', 'تأخیر (روز)', 'تأخیر (دقیقه)', 'مرخصی (روز)', 'مأموریت (روز)', 'نرخ ساعتی', 'حقوق پایه', 'اضافه‌کاری (تومان)', 'جمع کل (تومان)'];
            foreach ($emps as $e) {
                $st = $allStats[$e['id']] ?? empty_employee_stats();
                $hourly = (int)$e['hourly_rate'];
                $basePay = (int)round($st['regular_hours'] * $hourly);
                $otPay = (int)round($st['overtime_hours'] * $hourly * $otMult);
                $lines[] = [
                    $e['id'], trim($e['first_name'] . ' ' . $e['last_name']), $e['username'], $e['national_id'] ?? '',
                    $st['days_present'], $st['regular_hours'], $st['overtime_hours'], $st['worked_hours'],
                    $st['late_days'], $st['late_minutes'], $st['leave_days'], $st['mission_days'],
                    $hourly, $basePay, $otPay, $basePay + $otPay
                ];
            }

            header('Content-Type: text/csv; charset=UTF-8');
            header('Content-Disposition: attachment; filename="ravand-payroll-' . $startsOn . '-to-' . $endsOn . '.csv"');
            echo "\xEF\xBB\xBF";
            $out = fopen('php://output', 'w');
            foreach ($lines as $row) {
                fputcsv($out, $row);
            }
            fclose($out);
            exit;
        }

        // --- تولید مجدد QR برای نیرو ---
        if (preg_match('#^employees/([^/]+)/qr$#', $sub, $m) && $method === 'POST') {
            $id = $m[1];
            $stmt = $pdo->prepare("SELECT first_name, last_name FROM profiles WHERE id=? AND role='employee'");
            $stmt->execute([$id]);
            $emp = $stmt->fetch();
            if (!$emp) json_err('نیرو یافت نشد.', 404);

            $pairToken = gen_token(16);
            $pdo->prepare('UPDATE profiles SET pair_token=?, device_id=NULL, device_name=NULL, paired_at=NULL WHERE id=?')
                ->execute([$pairToken, $id]);
            $pdo->prepare('DELETE FROM api_tokens WHERE user_id=?')->execute([$id]);

            json_ok([
                'pair_token' => $pairToken,
                'qr_payload' => json_encode([
                    'type' => 'ravand_pair',
                    'api' => current_api_url(),
                    'token' => $pairToken,
                    'name' => trim($emp['first_name'] . ' ' . $emp['last_name']),
                ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES),
            ]);
        }

        // --- ثبت چهره مرجع نیرو توسط مدیر ---
        if (preg_match('#^employees/([^/]+)/face$#', $sub, $m) && $method === 'POST') {
            $id = $m[1];
            $b = read_json_body();
            $imageBase64 = $b['image_base64'] ?? '';
            $descriptor = $b['descriptor'] ?? '';
            if (is_array($descriptor)) {
                $descriptor = json_encode($descriptor);
            }

            $filename = null;
            if ($imageBase64 !== '') {
                $filename = save_base64_image($imageBase64, FACES_DIR, $id . '.jpg', MAX_FACE_BYTES);
                if (!$filename) json_err('فرمت یا حجم تصویر چهره معتبر نیست (حداکثر ۴۰۰ کیلوبایت).');
            }
            if (!$filename && $descriptor === '') {
                json_err('تصویر یا الگوی چهره ارسال نشده است.');
            }

            $pdo->prepare('UPDATE profiles SET face_image = COALESCE(?, face_image), face_descriptor = COALESCE(?, face_descriptor) WHERE id = ?')
                ->execute([$filename, $descriptor !== '' ? $descriptor : null, $id]);

            json_ok(['saved' => true, 'face_image' => $filename]);
        }

        // --- لیست شبکه‌های وای‌فای شرکت ---
        if ($sub === 'networks' && $method === 'GET') {
            $rows = $pdo->query('SELECT * FROM office_networks ORDER BY created_at DESC')->fetchAll();
            json_ok($rows);
        }

        // --- افزودن شبکه وای‌فای شرکت ---
        if ($sub === 'networks' && $method === 'POST') {
            $b = read_json_body();
            $label = trim($b['label'] ?? 'وای‌فای شرکت');
            $ssid = normalize_ssid($b['ssid'] ?? '');
            $bssid = normalize_mac($b['bssid'] ?? '');

            if ($ssid === '' && $bssid === '') {
                json_err('حداقل نام وای‌فای (SSID) یا مک‌آدرس (BSSID) را وارد کنید.');
            }

            $id = gen_uuid();
            $pdo->prepare('INSERT INTO office_networks (id, label, ssid, bssid, created_at) VALUES (?, ?, ?, ?, ?)')
                ->execute([$id, $label, $ssid, $bssid, date('Y-m-d H:i:s')]);
            json_ok(['id' => $id, 'label' => $label, 'ssid' => $ssid, 'bssid' => $bssid], 201);
        }

        // --- حذف شبکه وای‌فای شرکت ---
        if (preg_match('#^networks/([^/]+)$#', $sub, $m) && $method === 'DELETE') {
            $pdo->prepare('DELETE FROM office_networks WHERE id = ?')->execute([$m[1]]);
            json_ok(['deleted' => true]);
        }

        // --- لیست رویدادهای تردد ---
        if ($sub === 'events' && $method === 'GET') {
            $empId = trim($_GET['employee_id'] ?? '');
            $limit = max(1, min(300, (int)($_GET['limit'] ?? 100)));
            if ($empId !== '') {
                $stmt = $pdo->prepare(
                    "SELECT a.*, p.first_name, p.last_name FROM attendance_events a
                     LEFT JOIN profiles p ON p.id = a.employee_id
                     WHERE a.employee_id = ?
                     ORDER BY a.occurred_at DESC LIMIT {$limit}"
                );
                $stmt->execute([$empId]);
            } else {
                $stmt = $pdo->query(
                    "SELECT a.*, p.first_name, p.last_name FROM attendance_events a
                     LEFT JOIN profiles p ON p.id = a.employee_id
                     ORDER BY a.occurred_at DESC LIMIT {$limit}"
                );
            }
            json_ok($stmt->fetchAll());
        }

        // --- ثبت دستی ورود، خروج، مرخصی یا مأموریت توسط مدیر ---
        if ($sub === 'attendance/manual' && $method === 'POST') {
            $b = read_json_body();
            $empId = trim($b['employee_id'] ?? '');
            $kind = trim($b['kind'] ?? ''); // check_in | check_out | leave | mission
            $occurredAt = trim($b['occurred_at'] ?? date('Y-m-d H:i:s'));
            $note = trim($b['note'] ?? '');

            $allowedKinds = ['check_in', 'check_out', 'leave', 'mission'];
            if (!in_array($kind, $allowedKinds, true)) {
                json_err('نوع ثبت نامعتبر است.');
            }
            if ($empId === '') json_err('شناسه نیرو مشخص نیست.');

            $id = gen_uuid();
            $pdo->prepare(
                "INSERT INTO attendance_events (id, employee_id, kind, occurred_at, recorded_by, source, note)
                 VALUES (?, ?, ?, ?, 'admin', 'admin_manual', ?)"
            )->execute([$id, $empId, $kind, $occurredAt, $note]);

            // به‌روزرسانی وضعیت فعلی نیرو اگر تاریخ مربوط به امروز است
            if (substr($occurredAt, 0, 10) === date('Y-m-d')) {
                $newStatus = $kind === 'check_in' ? 'حاضر' : ($kind === 'leave' ? 'مرخصی' : ($kind === 'mission' ? 'مأموریت' : 'خارج‌شده'));
                $pdo->prepare('UPDATE profiles SET status = ? WHERE id = ?')->execute([$newStatus, $empId]);
            }

            json_ok(['id' => $id], 201);
        }

        // --- ویرایش تایم / نوع رویداد توسط مدیر ---
        if (preg_match('#^events/([^/]+)$#', $sub, $m) && $method === 'PUT') {
            $id = $m[1];
            $b = read_json_body();
            $occurredAt = trim($b['occurred_at'] ?? '');
            $kind = trim($b['kind'] ?? '');
            $note = trim($b['note'] ?? '');

            if ($occurredAt === '') json_err('زمان رویداد الزامی است.');
            $allowedKinds = ['check_in', 'check_out', 'leave', 'mission'];
            if ($kind !== '' && !in_array($kind, $allowedKinds, true)) {
                json_err('نوع رویداد نامعتبر است.');
            }

            if ($kind !== '') {
                $pdo->prepare('UPDATE attendance_events SET occurred_at = ?, kind = ?, note = ? WHERE id = ?')
                    ->execute([$occurredAt, $kind, $note, $id]);
            } else {
                $pdo->prepare('UPDATE attendance_events SET occurred_at = ?, note = ? WHERE id = ?')
                    ->execute([$occurredAt, $note, $id]);
            }
            json_ok(['updated' => true]);
        }

        // --- حذف رویداد توسط مدیر ---
        if (preg_match('#^events/([^/]+)$#', $sub, $m) && $method === 'DELETE') {
            $pdo->prepare('DELETE FROM attendance_events WHERE id = ?')->execute([$m[1]]);
            json_ok(['deleted' => true]);
        }

        // --- درخواست‌های مرخصی (لیست مدیر) ---
        if ($sub === 'leave-requests' && $method === 'GET') {
            $stmt = $pdo->query(
                "SELECT l.*, p.first_name, p.last_name, p.username FROM leave_requests l
                 LEFT JOIN profiles p ON p.id = l.employee_id
                 ORDER BY CASE WHEN l.status = 'pending' THEN 0 ELSE 1 END, l.created_at DESC"
            );
            json_ok($stmt->fetchAll());
        }

        // --- تأیید یا رد مرخصی توسط مدیر (در صورت تأیید خودکار رویداد مرخصی ثبت می‌شود) ---
        if (preg_match('#^leave-requests/([^/]+)/decide$#', $sub, $m) && $method === 'POST') {
            $id = $m[1];
            $b = read_json_body();
            $decision = trim($b['decision'] ?? ''); // approved | rejected
            $adminNote = trim($b['admin_note'] ?? '');
            if (!in_array($decision, ['approved', 'rejected'], true)) {
                json_err('تصمیم باید approved یا rejected باشد.');
            }

            $stmt = $pdo->prepare('SELECT * FROM leave_requests WHERE id = ?');
            $stmt->execute([$id]);
            $req = $stmt->fetch();
            if (!$req) json_err('درخواست یافت نشد.', 404);

            $now = date('Y-m-d H:i:s');
            $pdo->prepare("UPDATE leave_requests SET status=?, admin_note=?, decided_at=?, decided_by='admin' WHERE id=?")
                ->execute([$decision, $adminNote, $now, $id]);

            if ($decision === 'approved') {
                // ثبت خودکار مرخصی برای آن روز
                $evId = gen_uuid();
                $leaveTs = $req['leave_date'] . ' 09:00:00';
                $pdo->prepare(
                    "INSERT INTO attendance_events (id, employee_id, kind, occurred_at, recorded_by, source, note)
                     VALUES (?, ?, 'leave', ?, 'admin', 'leave_request_approved', ?)"
                )->execute([$evId, $req['employee_id'], $leaveTs, 'مرخصی تأییدشده: ' . ($req['reason'] ?: '')]);

                if ($req['leave_date'] === date('Y-m-d')) {
                    $pdo->prepare("UPDATE profiles SET status='مرخصی' WHERE id=?")->execute([$req['employee_id']]);
                }
            }

            json_ok(['decided' => $decision]);
        }

        // --- دوره‌های ماهانه ---
        if ($sub === 'periods' && $method === 'GET') {
            $rows = $pdo->query('SELECT * FROM payroll_periods ORDER BY starts_on DESC')->fetchAll();
            json_ok($rows);
        }

        if ($sub === 'periods' && $method === 'POST') {
            $b = read_json_body();
            $title = trim($b['title'] ?? '');
            $startsOn = trim($b['starts_on'] ?? '');
            $endsOn = trim($b['ends_on'] ?? '');
            if ($title === '' || $startsOn === '' || $endsOn === '') {
                json_err('عنوان و بازه تاریخ شروع و پایان دوره الزامی است.');
            }
            $id = gen_uuid();
            $pdo->prepare('INSERT INTO payroll_periods (id, title, starts_on, ends_on, created_at) VALUES (?, ?, ?, ?, ?)')
                ->execute([$id, $title, $startsOn, $endsOn, date('Y-m-d H:i:s')]);
            json_ok(['id' => $id], 201);
        }

        // --- محاسبه تایم و حقوق دوره ماهانه (تک‌کوئری بدون N+1) ---
        if ($sub === 'payroll' && $method === 'GET') {
            $startsOn = trim($_GET['starts_on'] ?? date('Y-m-01'));
            $endsOn = trim($_GET['ends_on'] ?? date('Y-m-t'));
            $settings = $pdo->query('SELECT work_hours_per_day, shift_start, grace_minutes, overtime_multiplier FROM app_settings WHERE id = 1')->fetch();
            $workHours = (float)($settings['work_hours_per_day'] ?? 8.0);
            $shiftStart = $settings['shift_start'] ?? '09:00';
            $graceMin = (int)($settings['grace_minutes'] ?? 15);
            $otMult = (float)($settings['overtime_multiplier'] ?? 1.4);

            $allStats = calculate_all_employee_stats($pdo, $startsOn, $endsOn, $workHours, $shiftStart, $graceMin);
            $emps = $pdo->query("SELECT id, first_name, last_name, username, hourly_rate FROM profiles WHERE role = 'employee' ORDER BY first_name ASC")->fetchAll();
            $report = [];
            foreach ($emps as $e) {
                $st = $allStats[$e['id']] ?? empty_employee_stats();
                $hourly = (int)$e['hourly_rate'];
                $basePay = (int)round($st['regular_hours'] * $hourly);
                $otPay = (int)round($st['overtime_hours'] * $hourly * $otMult);
                $report[] = [
                    'employee_id' => $e['id'],
                    'name' => trim($e['first_name'] . ' ' . $e['last_name']),
                    'username' => $e['username'],
                    'hourly_rate' => $hourly,
                    'worked_hours' => $st['worked_hours'],
                    'regular_hours' => $st['regular_hours'],
                    'overtime_hours' => $st['overtime_hours'],
                    'late_days' => $st['late_days'],
                    'late_minutes' => $st['late_minutes'],
                    'leave_days' => $st['leave_days'],
                    'mission_days' => $st['mission_days'],
                    'days_present' => $st['days_present'],
                    'base_pay' => $basePay,
                    'overtime_pay' => $otPay,
                    'estimated_pay' => $basePay + $otPay,
                ];
            }
            json_ok([
                'starts_on' => $startsOn,
                'ends_on' => $endsOn,
                'work_hours_per_day' => $workHours,
                'overtime_multiplier' => $otMult,
                'rows' => $report,
            ]);
        }

        // --- تنظیمات مدیر ---
        if ($sub === 'settings' && $method === 'GET') {
            $s = $pdo->query('SELECT org_name, work_hours_per_day, shift_start, grace_minutes, overtime_multiplier, theme, font, admin_username, face_match_threshold FROM app_settings WHERE id = 1')->fetch();
            json_ok($s);
        }

        if ($sub === 'settings' && $method === 'PUT') {
            $b = read_json_body();
            $cur = $pdo->query('SELECT * FROM app_settings WHERE id = 1')->fetch();
            $orgName = trim($b['org_name'] ?? $cur['org_name']);
            $workHours = (float)($b['work_hours_per_day'] ?? $cur['work_hours_per_day']);
            $shiftStart = trim($b['shift_start'] ?? ($cur['shift_start'] ?? '09:00'));
            $graceMin = (int)($b['grace_minutes'] ?? ($cur['grace_minutes'] ?? 15));
            $otMult = (float)($b['overtime_multiplier'] ?? ($cur['overtime_multiplier'] ?? 1.4));
            $theme = trim($b['theme'] ?? $cur['theme']);
            $font = trim($b['font'] ?? $cur['font']);
            $adminUser = trim($b['admin_username'] ?? $cur['admin_username']);
            $threshold = (float)($b['face_match_threshold'] ?? $cur['face_match_threshold']);
            $newPass = (string)($b['admin_password'] ?? '');

            if ($newPass !== '') {
                $curPass = (string)($b['current_admin_password'] ?? '');
                if (!password_verify($curPass, $cur['admin_password_hash'])) {
                    json_err('رمز عبور فعلی مدیر نادرست است.', 400);
                }
                $hash = password_hash($newPass, PASSWORD_DEFAULT);
                $pdo->prepare('UPDATE app_settings SET org_name=?, work_hours_per_day=?, shift_start=?, grace_minutes=?, overtime_multiplier=?, theme=?, font=?, admin_username=?, admin_password_hash=?, face_match_threshold=? WHERE id=1')
                    ->execute([$orgName, $workHours, $shiftStart, $graceMin, $otMult, $theme, $font, $adminUser, $hash, $threshold]);
                log_audit($pdo, 'admin', 'update_settings_and_password', 'settings', 'تغییر تنظیمات و رمز مدیر');
            } else {
                $pdo->prepare('UPDATE app_settings SET org_name=?, work_hours_per_day=?, shift_start=?, grace_minutes=?, overtime_multiplier=?, theme=?, font=?, admin_username=?, face_match_threshold=? WHERE id=1')
                    ->execute([$orgName, $workHours, $shiftStart, $graceMin, $otMult, $theme, $font, $adminUser, $threshold]);
                log_audit($pdo, 'admin', 'update_settings', 'settings', 'به‌روزرسانی تنظیمات سازمان');
            }
            json_ok(['saved' => true]);
        }

        json_err('مسیر مدیر یافت نشد: ' . $sub, 404);
    }

    // =========================================================
    // مسیرهای اختصاصی نیرو (Employee Routes)
    // =========================================================
    if (strpos($route, 'employee/') === 0) {
        $auth = require_auth($pdo, 'employee');
        $empId = $auth['user_id'];
        $sub = substr($route, 9);

        // --- داشبورد نیرو ---
        if ($sub === 'dashboard' && $method === 'GET') {
            $stmt = $pdo->prepare("SELECT * FROM profiles WHERE id = ? AND role = 'employee' LIMIT 1");
            $stmt->execute([$empId]);
            $emp = $stmt->fetch();
            if (!$emp) json_err('حساب نیرو یافت نشد.', 404);

            $settings = $pdo->query('SELECT org_name, work_hours_per_day, face_match_threshold FROM app_settings WHERE id = 1')->fetch();
            $workHours = (float)($settings['work_hours_per_day'] ?? 8.0);
            $st = calculate_employee_stats($pdo, $empId, date('Y-m-01'), date('Y-m-t'), $workHours);

            $networks = $pdo->query('SELECT id, label, ssid, bssid FROM office_networks ORDER BY created_at DESC')->fetchAll();

            $evStmt = $pdo->prepare('SELECT * FROM attendance_events WHERE employee_id = ? ORDER BY occurred_at DESC LIMIT 30');
            $evStmt->execute([$empId]);
            $events = $evStmt->fetchAll();

            $lrStmt = $pdo->prepare('SELECT * FROM leave_requests WHERE employee_id = ? ORDER BY created_at DESC LIMIT 20');
            $lrStmt->execute([$empId]);
            $leaves = $lrStmt->fetchAll();

            json_ok([
                'employee' => [
                    'id' => $emp['id'],
                    'name' => $emp['first_name'],
                    'family' => $emp['last_name'],
                    'username' => $emp['username'],
                    'status' => $emp['status'],
                    'initials' => $emp['initials'],
                    'color' => $emp['color'],
                    'has_face' => !empty($emp['face_image']) || !empty($emp['face_descriptor']),
                    'face_descriptor' => $emp['face_descriptor'],
                ],
                'org_name' => $settings['org_name'],
                'face_match_threshold' => (float)($settings['face_match_threshold'] ?? 0.65),
                'stats' => $st,
                'allowed_networks' => $networks,
                'events' => $events,
                'leave_requests' => $leaves,
                'server_time' => date('Y-m-d H:i:s'),
            ]);
        }

        // --- ثبت ورود یا خروج نیرو (وای‌فای لوکال + اسکن چهره + جلوگیری از ثبت تکراری) ---
        if ($sub === 'attendance' && $method === 'POST') {
            $b = read_json_body();
            $kind = trim($b['kind'] ?? ''); // check_in | check_out
            if (!in_array($kind, ['check_in', 'check_out'], true)) {
                json_err('نوع ثبت فقط می‌تواند ورود یا خروج باشد.');
            }

            // بررسی فعال بودن حساب کاربری
            $actStmt = $pdo->prepare('SELECT is_active, face_image, face_descriptor FROM profiles WHERE id = ?');
            $actStmt->execute([$empId]);
            $empFace = $actStmt->fetch();
            if (!$empFace || (isset($empFace['is_active']) && (int)$empFace['is_active'] === 0)) {
                json_err('حساب کاربری شما غیرفعال شده است.', 403);
            }

            $ssid = (string)($b['wifi_ssid'] ?? '');
            $bssid = (string)($b['wifi_bssid'] ?? '');
            $faceVerified = !empty($b['face_verified']);
            $faceScore = (float)($b['face_score'] ?? 0.0);
            $selfieBase64 = (string)($b['selfie_base64'] ?? '');

            // ۱) بررسی اجباری وای‌فای مجاز شرکت روی سرور
            $wifiCheck = verify_wifi_allowed($pdo, $ssid, $bssid);
            if (!$wifiCheck['ok']) {
                json_err($wifiCheck['message'], 403, ['reason' => 'wifi']);
            }

            // ۲) بررسی اجباری تأیید چهره و حداقل امتیاز شباهت روی سرور
            $hasRefFace = !empty($empFace['face_image']) || !empty($empFace['face_descriptor']);
            if (!$hasRefFace) {
                json_err('چهره شما هنوز توسط مدیر در سیستم تعریف نشده است. لطفاً به مدیر مراجعه کنید.', 403, ['reason' => 'no_face']);
            }
            $threshold = (float)($pdo->query('SELECT face_match_threshold FROM app_settings WHERE id = 1')->fetchColumn() ?: 0.65);
            if (!$faceVerified || $faceScore < $threshold) {
                json_err('تأیید چهره ناموفق بود یا امتیاز تطابق کافی نیست. لطفاً مجدداً مقابل دوربین قرار بگیرید.', 403, ['reason' => 'face']);
            }

            // ۳) جلوگیری از ثبت تکراری ورود یا خروج نامعتبر
            $lastStmt = $pdo->prepare("SELECT kind FROM attendance_events WHERE employee_id = ? AND kind IN ('check_in','check_out','auto_checkout') ORDER BY occurred_at DESC LIMIT 1");
            $lastStmt->execute([$empId]);
            $lastKind = $lastStmt->fetchColumn();
            if ($kind === 'check_in' && $lastKind === 'check_in') {
                json_err('شما هم‌اکنون در شرکت حاضر هستید. ابتدا باید خروج خود را ثبت کنید.', 409, ['reason' => 'already_checked_in']);
            }
            if ($kind === 'check_out' && $lastKind !== 'check_in') {
                json_err('هنوز ورودی برای شما ثبت نشده است. ابتدا ورود خود را ثبت کنید.', 409, ['reason' => 'not_checked_in']);
            }

            // ذخیره اختیاری سلفی تردد (حداکثر ۱۸۰ کیلوبایت روی دیسک، نه دیتابیس!)
            $selfieFile = null;
            if ($selfieBase64 !== '') {
                $selfieFile = save_base64_image($selfieBase64, SELFIES_DIR, $empId . '_' . time() . '.jpg', MAX_SELFIE_BYTES);
            }

            $now = date('Y-m-d H:i:s');
            $id = gen_uuid();
            $pdo->prepare(
                "INSERT INTO attendance_events (id, employee_id, kind, occurred_at, recorded_by, source, wifi_ssid, wifi_bssid, face_verified, face_score, selfie_image, note)
                 VALUES (?, ?, ?, ?, ?, 'mobile_face_wifi', ?, ?, 1, ?, ?, ?)"
            )->execute([
                $id, $empId, $kind, $now, $empId,
                normalize_ssid($ssid), normalize_mac($bssid),
                round($faceScore, 3), $selfieFile,
                $kind === 'check_in' ? 'ورود با چهره و وای‌فای شرکت' : 'خروج با چهره و وای‌فای شرکت',
            ]);

            $newStatus = $kind === 'check_in' ? 'حاضر' : 'خارج‌شده';
            $pdo->prepare('UPDATE profiles SET status = ? WHERE id = ?')->execute([$newStatus, $empId]);

            json_ok([
                'id' => $id,
                'kind' => $kind,
                'status' => $newStatus,
                'occurred_at' => $now,
                'matched_network' => $wifiCheck['matched']['label'] ?? '',
            ], 201);
        }

        // --- ثبت درخواست مرخصی نیرو (با جلوگیری از ثبت تکراری در یک روز) ---
        if ($sub === 'leave-requests' && $method === 'POST') {
            $b = read_json_body();
            $leaveDate = trim($b['leave_date'] ?? '');
            $reason = trim($b['reason'] ?? '');
            if (!preg_match('/^\d{4}-\d{2}-\d{2}$/', $leaveDate)) {
                json_err('تاریخ مرخصی نامعتبر است (فرمت: YYYY-MM-DD).');
            }

            $dupStmt = $pdo->prepare("SELECT COUNT(*) FROM leave_requests WHERE employee_id = ? AND leave_date = ? AND status IN ('pending','approved')");
            $dupStmt->execute([$empId, $leaveDate]);
            if ((int)$dupStmt->fetchColumn() > 0) {
                json_err('برای این تاریخ قبلاً درخواست مرخصی ثبت شده است.', 409);
            }

            $id = gen_uuid();
            $pdo->prepare(
                "INSERT INTO leave_requests (id, employee_id, leave_date, reason, status, created_at)
                 VALUES (?, ?, ?, ?, 'pending', ?)"
            )->execute([$id, $empId, $leaveDate, $reason, date('Y-m-d H:i:s')]);

            json_ok(['id' => $id, 'status' => 'pending'], 201);
        }

        if ($sub === 'leave-requests' && $method === 'GET') {
            $stmt = $pdo->prepare('SELECT * FROM leave_requests WHERE employee_id = ? ORDER BY created_at DESC');
            $stmt->execute([$empId]);
            json_ok($stmt->fetchAll());
        }

        json_err('مسیر نیرو یافت نشد: ' . $sub, 404);
    }

    json_err('مسیر API نامعتبر است: ' . $route, 404);
} catch (Throwable $e) {
    json_err('خطای سرور: ' . $e->getMessage(), 500);
}
