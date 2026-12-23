<?php
/**
 * توابع کمکی بک‌اند رَوَند
 */

function json_ok($data = null, int $status = 200): void {
    http_response_code($status);
    echo json_encode(['ok' => true, 'data' => $data], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function json_err(string $message, int $status = 400, $extra = null): void {
    http_response_code($status);
    $payload = ['ok' => false, 'message' => $message];
    if ($extra !== null) {
        $payload['data'] = $extra;
    }
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

function read_json_body(): array {
    $raw = file_get_contents('php://input');
    if (!$raw) {
        return [];
    }
    $decoded = json_decode($raw, true);
    return is_array($decoded) ? $decoded : [];
}

function gen_uuid(): string {
    $data = random_bytes(16);
    $data[6] = chr((ord($data[6]) & 0x0f) | 0x40);
    $data[8] = chr((ord($data[8]) & 0x3f) | 0x80);
    return vsprintf('%s%s-%s-%s-%s-%s%s%s', str_split(bin2hex($data), 4));
}

function gen_token(int $bytes = 24): string {
    return bin2hex(random_bytes($bytes));
}

function normalize_ssid(?string $ssid): string {
    if ($ssid === null) return '';
    $s = trim($ssid);
    // حذف کوتیشن‌های اضافی که اندروید دور SSID می‌گذارد
    if (strlen($s) >= 2 && $s[0] === '"' && $s[strlen($s) - 1] === '"') {
        $s = substr($s, 1, -1);
    }
    return trim($s);
}

function normalize_mac(?string $mac): string {
    if ($mac === null) return '';
    $clean = strtoupper(preg_replace('/[^0-9A-Fa-f]/', '', $mac));
    if (strlen($clean) !== 12) {
        return strtoupper(trim($mac));
    }
    return implode(':', str_split($clean, 2));
}

function first_char(string $text): string {
    $t = trim($text);
    if ($t === '') return '؟';
    return function_exists('mb_substr') ? mb_substr($t, 0, 1, 'UTF-8') : substr($t, 0, 1);
}

function save_base64_image(string $base64, string $dir, string $filename, int $maxBytes = 409600): ?string {
    if (trim($base64) === '') return null;
    if (preg_match('/^data:image\/(\w+);base64,/', $base64, $m)) {
        $base64 = substr($base64, strlen($m[0]));
    }
    $bytes = base64_decode($base64, true);
    if ($bytes === false || strlen($bytes) < 32 || strlen($bytes) > $maxBytes) {
        return null;
    }
    $path = rtrim($dir, '/\\') . DIRECTORY_SEPARATOR . $filename;
    if (@file_put_contents($path, $bytes) === false) {
        return null;
    }
    return $filename;
}

/**
 * محاسبه آمار همه کارمندان با فقط یک کوئری (حذف کامل مشکل N+1 برای مصرف حداقلی MySQL)
 */
function calculate_all_employee_stats(
    PDO $pdo,
    string $startsOn,
    string $endsOn,
    float $workHoursPerDay = 8.0,
    string $shiftStart = '09:00',
    int $graceMinutes = 15
): array {
    $stmt = $pdo->prepare(
        'SELECT employee_id, kind, occurred_at FROM attendance_events
         WHERE occurred_at >= ? AND occurred_at <= ?
         ORDER BY employee_id ASC, occurred_at ASC'
    );
    $stmt->execute([$startsOn . ' 00:00:00', $endsOn . ' 23:59:59']);

    $grouped = [];
    while ($row = $stmt->fetch(PDO::FETCH_ASSOC)) {
        $grouped[$row['employee_id']][] = $row;
    }

    $results = [];
    foreach ($grouped as $empId => $events) {
        $results[$empId] = compute_stats_from_events($events, $workHoursPerDay, $shiftStart, $graceMinutes);
    }
    return $results;
}

function compute_stats_from_events(array $events, float $workHoursPerDay, string $shiftStart, int $graceMinutes): array {
    $workedMinutes = 0.0;
    $leaveDays = [];
    $missionDays = [];
    $firstCheckInPerDay = [];
    $openCheckIn = null;
    $openDay = null;
    $dailyMinutes = [];
    $lastCheckInAt = null;
    $lastCheckOutAt = null;

    foreach ($events as $ev) {
        $kind = $ev['kind'];
        $ts = strtotime($ev['occurred_at']);
        if ($ts === false) continue;
        $day = date('Y-m-d', $ts);

        if ($kind === 'check_in') {
            $openCheckIn = $ts;
            $openDay = $day;
            $lastCheckInAt = $ev['occurred_at'];
            if (!isset($firstCheckInPerDay[$day])) $firstCheckInPerDay[$day] = $ts;
        } elseif ($kind === 'check_out' || $kind === 'auto_checkout') {
            $lastCheckOutAt = $ev['occurred_at'];
            if ($openCheckIn !== null && $ts > $openCheckIn) {
                $diffMin = ($ts - $openCheckIn) / 60.0;
                if ($diffMin <= 24 * 60) {
                    $workedMinutes += $diffMin;
                    $dailyMinutes[$openDay ?? $day] = ($dailyMinutes[$openDay ?? $day] ?? 0.0) + $diffMin;
                }
            }
            $openCheckIn = null;
            $openDay = null;
        } elseif ($kind === 'leave' || $kind === 'leave_start') {
            $leaveDays[$day] = true;
        } elseif ($kind === 'mission') {
            $missionDays[$day] = true;
        }
    }

    if ($openCheckIn !== null) {
        $now = time();
        $today = date('Y-m-d', $now);
        if ($openDay === $today && $now > $openCheckIn) {
            $diffMin = min(($now - $openCheckIn) / 60.0, 16 * 60);
            $workedMinutes += $diffMin;
            $dailyMinutes[$today] = ($dailyMinutes[$today] ?? 0.0) + $diffMin;
        }
    }

    $overtimeMinutes = 0.0;
    $stdMinPerDay = max(1.0, $workHoursPerDay) * 60.0;
    foreach ($dailyMinutes as $mins) {
        if ($mins > $stdMinPerDay) $overtimeMinutes += ($mins - $stdMinPerDay);
    }

    $lateDays = 0;
    $lateMinutes = 0;
    if (preg_match('/^(\d{2}):(\d{2})$/', $shiftStart)) {
        foreach ($firstCheckInPerDay as $d => $checkInTs) {
            $expected = strtotime($d . ' ' . $shiftStart . ':00');
            if ($expected !== false && $checkInTs > $expected + ($graceMinutes * 60)) {
                $lateDays++;
                $lateMinutes += (int)floor(($checkInTs - $expected) / 60.0);
            }
        }
    }

    $todayStr = date('Y-m-d');
    $regularMinutes = max(0.0, $workedMinutes - $overtimeMinutes);

    return [
        'worked_hours' => round($workedMinutes / 60.0, 2),
        'regular_hours' => round($regularMinutes / 60.0, 2),
        'today_hours' => round(($dailyMinutes[$todayStr] ?? 0.0) / 60.0, 2),
        'overtime_hours' => round($overtimeMinutes / 60.0, 2),
        'late_days' => $lateDays,
        'late_minutes' => $lateMinutes,
        'leave_days' => count($leaveDays),
        'mission_days' => count($missionDays),
        'days_present' => count($dailyMinutes),
        'is_open' => $openCheckIn !== null,
        'last_check_in' => $lastCheckInAt,
        'last_check_out' => $lastCheckOutAt,
    ];
}

function empty_employee_stats(): array {
    return [
        'worked_hours' => 0.0, 'regular_hours' => 0.0, 'today_hours' => 0.0,
        'overtime_hours' => 0.0, 'late_days' => 0, 'late_minutes' => 0,
        'leave_days' => 0, 'mission_days' => 0, 'days_present' => 0, 'is_open' => false,
        'last_check_in' => null, 'last_check_out' => null,
    ];
}

/**
 * پاک‌سازی خودکار داده‌های قدیمی برای سبک ماندن دیتابیس و هاست
 */
function prune_old_data(PDO $pdo): array {
    $tokenCutoff = date('Y-m-d H:i:s', time() - (TOKEN_TTL_DAYS * 86400));
    $auditCutoff = date('Y-m-d H:i:s', time() - (AUDIT_RETENTION_DAYS * 86400));
    $selfieCutoff = date('Y-m-d H:i:s', time() - (SELFIE_RETENTION_DAYS * 86400));
    $loginCutoff = time() - 86400;

    $t1 = $pdo->prepare('DELETE FROM api_tokens WHERE COALESCE(last_used_at, created_at) < ?');
    $t1->execute([$tokenCutoff]);
    $tokensRemoved = $t1->rowCount();

    $t2 = $pdo->prepare('DELETE FROM login_attempts WHERE attempted_at < ?');
    $t2->execute([$loginCutoff]);

    $t3 = $pdo->prepare('DELETE FROM audit_logs WHERE created_at < ?');
    $t3->execute([$auditCutoff]);
    $auditsRemoved = $t3->rowCount();

    $sStmt = $pdo->prepare("SELECT id, selfie_image FROM attendance_events WHERE selfie_image IS NOT NULL AND occurred_at < ?");
    $sStmt->execute([$selfieCutoff]);
    $selfiesRemoved = 0;
    while ($row = $sStmt->fetch(PDO::FETCH_ASSOC)) {
        $path = SELFIES_DIR . DIRECTORY_SEPARATOR . basename($row['selfie_image']);
        if (is_file($path)) @unlink($path);
        $pdo->prepare('UPDATE attendance_events SET selfie_image = NULL WHERE id = ?')->execute([$row['id']]);
        $selfiesRemoved++;
    }

    return [
        'tokens_pruned' => $tokensRemoved,
        'audits_pruned' => $auditsRemoved,
        'selfies_pruned' => $selfiesRemoved,
    ];
}

function pick_color(int $index = 0): string {
    $palette = ['#DFF3EB', '#E6EEFD', '#FCE8EE', '#FFF0DC', '#EDE7FC', '#E3F4F6'];
    return $palette[abs($index) % count($palette)];
}

function current_api_url(): string {
    $scheme = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') ? 'https' : 'http';
    if (!empty($_SERVER['HTTP_X_FORWARDED_PROTO'])) {
        $scheme = $_SERVER['HTTP_X_FORWARDED_PROTO'];
    }
    $host = $_SERVER['HTTP_HOST'] ?? 'localhost';
    $script = $_SERVER['SCRIPT_NAME'] ?? '/api.php';
    return $scheme . '://' . $host . $script;
}

function verify_wifi_allowed(PDO $pdo, string $ssid, string $bssid): array {
    $stmt = $pdo->query('SELECT id, label, ssid, bssid FROM office_networks ORDER BY created_at DESC');
    $networks = $stmt->fetchAll();

    // اگر مدیر هیچ شبکه‌ای تعریف نکرده باشد، اجازه رد می‌شود تا امنیت حفظ شود
    if (empty($networks)) {
        return [
            'ok' => false,
            'message' => 'هنوز هیچ شبکه وای‌فای شرکت توسط مدیر تعریف نشده است. از مدیر بخواهید در بخش تنظیمات، وای‌فای شرکت را ثبت کند.',
            'matched' => null,
        ];
    }

    $inSsid = strtolower(normalize_ssid($ssid));
    $inMac = normalize_mac($bssid);

    // در اندروید اگر مجوز لوکیشن نباشد SSID برابر <unknown ssid> و BSSID برابر 02:00:00:00:00:00 است
    if (($inSsid === '' || $inSsid === '<unknown ssid>') && ($inMac === '' || $inMac === '02:00:00:00:00:00')) {
        return [
            'ok' => false,
            'message' => 'اطلاعات وای‌فای موبایل دریافت نشد. لطفاً به وای‌فای شرکت متصل شوید و دسترسی موقعیت مکانی (Location) را فعال کنید.',
            'matched' => null,
        ];
    }

    foreach ($networks as $net) {
        $netSsid = strtolower(normalize_ssid($net['ssid'] ?? ''));
        $netMac = normalize_mac($net['bssid'] ?? '');

        $macMatch = ($netMac !== '' && $inMac !== '' && $inMac !== '02:00:00:00:00:00' && $netMac === $inMac);
        $ssidMatch = ($netSsid !== '' && $inSsid !== '' && $inSsid !== '<unknown ssid>' && $netSsid === $inSsid);

        if ($macMatch || $ssidMatch) {
            return ['ok' => true, 'message' => 'متصل به شبکه مجاز', 'matched' => $net];
        }
    }

    $names = array_map(function ($n) {
        $parts = [];
        if (!empty($n['ssid'])) $parts[] = $n['ssid'];
        if (!empty($n['bssid'])) $parts[] = $n['bssid'];
        return ($n['label'] ?: 'شبکه شرکت') . ' (' . implode(' / ', $parts) . ')';
    }, $networks);

    return [
        'ok' => false,
        'message' => 'شما به وای‌فای مجاز شرکت متصل نیستید. شبکه‌های مجاز: ' . implode('، ', $names),
        'matched' => null,
    ];
}

/**
 * ثبت لاگ امنیتی تغییرات حساس مدیر
 */
function log_audit(PDO $pdo, string $actorId, string $action, ?string $targetId = null, string $details = ''): void {
    try {
        $stmt = $pdo->prepare(
            'INSERT INTO audit_logs (id, actor_id, action, target_id, details, created_at)
             VALUES (?, ?, ?, ?, ?, ?)'
        );
        $stmt->execute([gen_uuid(), $actorId, $action, $targetId, $details, date('Y-m-d H:i:s')]);
    } catch (Throwable $e) {}
}

/**
 * محافظت در برابر حملات Brute-Force روی ورود مدیر (حداکثر ۱۰ تلاش ناموفق در ۵ دقیقه)
 */
function check_login_rate_limit(PDO $pdo, string $ip): void {
    $window = time() - 300;
    try {
        $pdo->prepare('DELETE FROM login_attempts WHERE attempted_at < ?')->execute([$window]);
        $stmt = $pdo->prepare('SELECT COUNT(*) FROM login_attempts WHERE ip = ? AND attempted_at >= ?');
        $stmt->execute([$ip, $window]);
        if ((int)$stmt->fetchColumn() >= 10) {
            json_err('تعداد تلاش‌های ناموفق بیش از حد مجاز است. لطفاً ۵ دقیقه صبر کنید.', 429);
        }
    } catch (Throwable $e) {}
}

function record_failed_login(PDO $pdo, string $ip): void {
    try {
        $pdo->prepare('INSERT INTO login_attempts (ip, attempted_at) VALUES (?, ?)')->execute([$ip, time()]);
    } catch (Throwable $e) {}
}

function clear_failed_logins(PDO $pdo, string $ip): void {
    try {
        $pdo->prepare('DELETE FROM login_attempts WHERE ip = ?')->execute([$ip]);
    } catch (Throwable $e) {}
}

/**
 * محاسبه دقیق ساعت کارکرد، تأخیر، اضافه‌کاری، مرخصی و مأموریت برای هر کارمند در بازه تاریخی
 */
function calculate_employee_stats(
    PDO $pdo,
    string $empId,
    string $startsOn,
    string $endsOn,
    float $workHoursPerDay = 8.0,
    string $shiftStart = '09:00',
    int $graceMinutes = 15
): array {
    $startTs = $startsOn . ' 00:00:00';
    $endTs = $endsOn . ' 23:59:59';

    $stmt = $pdo->prepare(
        'SELECT id, kind, occurred_at, note FROM attendance_events
         WHERE employee_id = ? AND occurred_at >= ? AND occurred_at <= ?
         ORDER BY occurred_at ASC'
    );
    $stmt->execute([$empId, $startTs, $endTs]);
    $events = $stmt->fetchAll();

    $workedMinutes = 0.0;
    $leaveDays = [];
    $missionDays = [];
    $firstCheckInPerDay = [];
    $openCheckIn = null;
    $openDay = null;
    $dailyMinutes = [];

    foreach ($events as $ev) {
        $kind = $ev['kind'];
        $ts = strtotime($ev['occurred_at']);
        if ($ts === false) continue;
        $day = date('Y-m-d', $ts);

        if ($kind === 'check_in') {
            $openCheckIn = $ts;
            $openDay = $day;
            if (!isset($firstCheckInPerDay[$day])) {
                $firstCheckInPerDay[$day] = $ts;
            }
        } elseif ($kind === 'check_out' || $kind === 'auto_checkout') {
            if ($openCheckIn !== null && $ts > $openCheckIn) {
                $diffMin = ($ts - $openCheckIn) / 60.0;
                // جلوگیری از محاسبه شیفت‌های غیرمنطقی بیش از ۲۴ ساعت
                if ($diffMin <= 24 * 60) {
                    $workedMinutes += $diffMin;
                    $dailyMinutes[$openDay ?? $day] = ($dailyMinutes[$openDay ?? $day] ?? 0.0) + $diffMin;
                }
            }
            $openCheckIn = null;
            $openDay = null;
        } elseif ($kind === 'leave' || $kind === 'leave_start') {
            $leaveDays[$day] = true;
        } elseif ($kind === 'mission') {
            $missionDays[$day] = true;
        }
    }

    // اگر امروز کارمند هنوز داخل شرکت است، تا لحظه فعلی محاسبه شود
    if ($openCheckIn !== null) {
        $now = time();
        $today = date('Y-m-d', $now);
        if ($openDay === $today && $now > $openCheckIn) {
            $diffMin = min(($now - $openCheckIn) / 60.0, 16 * 60);
            $workedMinutes += $diffMin;
            $dailyMinutes[$today] = ($dailyMinutes[$today] ?? 0.0) + $diffMin;
        }
    }

    // محاسبه اضافه‌کاری روزانه
    $overtimeMinutes = 0.0;
    $stdMinPerDay = max(1.0, $workHoursPerDay) * 60.0;
    foreach ($dailyMinutes as $d => $mins) {
        if ($mins > $stdMinPerDay) {
            $overtimeMinutes += ($mins - $stdMinPerDay);
        }
    }

    // محاسبه تأخیر ورود (بر اساس shift_start + grace_minutes)
    $lateDays = 0;
    $lateMinutes = 0;
    if (preg_match('/^(\d{2}):(\d{2})$/', $shiftStart)) {
        foreach ($firstCheckInPerDay as $d => $checkInTs) {
            $expected = strtotime($d . ' ' . $shiftStart . ':00');
            if ($expected !== false && $checkInTs > $expected + ($graceMinutes * 60)) {
                $lateDays++;
                $lateMinutes += (int)floor(($checkInTs - $expected) / 60.0);
            }
        }
    }

    $todayStr = date('Y-m-d');
    $todayHours = round(($dailyMinutes[$todayStr] ?? 0.0) / 60.0, 2);
    $regularMinutes = max(0.0, $workedMinutes - $overtimeMinutes);

    return [
        'worked_hours' => round($workedMinutes / 60.0, 2),
        'regular_hours' => round($regularMinutes / 60.0, 2),
        'today_hours' => $todayHours,
        'overtime_hours' => round($overtimeMinutes / 60.0, 2),
        'late_days' => $lateDays,
        'late_minutes' => $lateMinutes,
        'leave_days' => count($leaveDays),
        'mission_days' => count($missionDays),
        'days_present' => count($dailyMinutes),
        'is_open' => $openCheckIn !== null,
    ];
}
