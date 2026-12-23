<?php
/**
 * تست جامع End-to-End سامانه رَوَند (نسخه ۲)
 * شبیه‌سازی کامل ۱ مدیر و ۱۰ کارمند با تمام سناریوهای عملیاتی، امنیتی و مالی
 */

$port = 18765;
$tmpDb = sys_get_temp_dir() . DIRECTORY_SEPARATOR . 'ravand_e2e_' . time() . '_' . rand(1000, 9999) . '.db';
$docRoot = realpath(__DIR__ . '/..');
$baseUrl = "http://127.0.0.1:$port/api.php";

// راه‌اندازی سرور داخلی PHP با دیتابیس ایزوله
$env = getenv();
if (!is_array($env)) $env = [];
$env['RAVAND_SQLITE_PATH'] = $tmpDb;
$nullDev = (DIRECTORY_SEPARATOR === '\\') ? 'NUL' : '/dev/null';
$desc = [0 => ['pipe', 'r'], 1 => ['file', $nullDev, 'a'], 2 => ['file', $nullDev, 'a']];
$cmd = [PHP_BINARY, '-S', "127.0.0.1:$port", '-t', $docRoot];
$proc = proc_open($cmd, $desc, $pipes, $docRoot, $env);

if (!is_resource($proc)) {
    fwrite(STDERR, "FAILED to start PHP built-in server.\n");
    exit(1);
}

// صبر برای آماده شدن سرور
$ready = false;
for ($i = 0; $i < 30; $i++) {
    usleep(100000);
    $ctx = stream_context_create(['http' => ['timeout' => 1, 'ignore_errors' => true]]);
    $r = @file_get_contents("$baseUrl?r=health", false, $ctx);
    if ($r !== false && strpos($r, 'Ravand API') !== false) {
        $ready = true;
        break;
    }
}
if (!$ready) {
    proc_terminate($proc);
    fwrite(STDERR, "Server did not become ready in time.\n");
    exit(1);
}

$passed = 0;
$failed = 0;
$failures = [];

function req(string $method, string $route, ?array $body = null, ?string $token = null, array $query = []): array {
    global $baseUrl;
    $q = array_merge(['r' => $route], $query);
    $url = $baseUrl . '?' . http_build_query($q);
    $headers = ["Accept: application/json", "Content-Type: application/json"];
    if ($token) $headers[] = "Authorization: Bearer $token";
    $opts = [
        'http' => [
            'method' => $method,
            'header' => implode("\r\n", $headers) . "\r\n",
            'ignore_errors' => true,
            'timeout' => 10,
        ],
    ];
    if ($body !== null) {
        $opts['http']['content'] = json_encode($body, JSON_UNESCAPED_UNICODE);
    }
    $ctx = stream_context_create($opts);
    $raw = file_get_contents($url, false, $ctx);
    $status = 0;
    if (isset($http_response_header[0]) && preg_match('/\s(\d{3})\s/', $http_response_header[0], $m)) {
        $status = (int)$m[1];
    }
    $json = json_decode($raw ?: '', true);
    return ['status' => $status, 'raw' => $raw, 'json' => $json];
}

function assert_ok(bool $cond, string $name, string $detail = ''): void {
    global $passed, $failed, $failures;
    if ($cond) {
        $passed++;
        echo "  [PASS] $name\n";
    } else {
        $failed++;
        $msg = "  [FAIL] $name" . ($detail ? " => $detail" : '');
        $failures[] = $msg;
        echo "$msg\n";
    }
}

echo "\n=== شروع تست جامع رَوَند (۱ مدیر + ۱۰ کارمند) ===\n\n";

// 1. سلامت سرویس
$r = req('GET', 'health');
assert_ok($r['status'] === 200 && ($r['json']['ok'] ?? false), '01. Health check endpoint');

// 2. دسترسی بدون توکن رد شود
$r = req('GET', 'admin/dashboard');
assert_ok($r['status'] === 401, '02. Unauthorized admin/dashboard rejected (401)');

// 3. ورود مدیر با رمز اشتباه رد شود
$r = req('POST', 'admin/login', ['username' => 'admin', 'password' => 'wrongpass']);
assert_ok($r['status'] === 401, '03. Admin wrong password rejected (401)');

// 4. ورود مدیر با رمز صحیح
$r = req('POST', 'admin/login', ['username' => 'admin', 'password' => 'admin']);
assert_ok($r['status'] === 200 && !empty($r['json']['data']['token']), '04. Admin login success (admin/admin)');
$adminToken = $r['json']['data']['token'] ?? '';

// 5. تعریف ۱۰ کارمند متفاوت
$empSpecs = [
    ['name' => 'سارا',   'family' => 'کریمی',   'username' => 'sara.k',   'hourly' => 200000, 'leave' => 24],
    ['name' => 'آرمان',  'family' => 'رضایی',   'username' => 'arman.r',  'hourly' => 180000, 'leave' => 24],
    ['name' => 'پارسا',  'family' => 'محمدی',   'username' => 'parsa.m',  'hourly' => 220000, 'leave' => 16],
    ['name' => 'نگار',   'family' => 'احمدی',   'username' => 'negar.a',  'hourly' => 190000, 'leave' => 24],
    ['name' => 'کیان',   'family' => 'حسینی',   'username' => 'kian.h',   'hourly' => 175000, 'leave' => 24],
    ['name' => 'مینا',   'family' => 'صادقی',   'username' => 'mina.s',   'hourly' => 210000, 'leave' => 24],
    ['name' => 'امیر',   'family' => 'جلالی',   'username' => 'amir.j',   'hourly' => 160000, 'leave' => 20],
    ['name' => 'زهرا',   'family' => 'مرادی',   'username' => 'zahra.m',  'hourly' => 205000, 'leave' => 24],
    ['name' => 'رضا',    'family' => 'اکبری',   'username' => 'reza.a',   'hourly' => 195000, 'leave' => 24],
    ['name' => 'هدی',    'family' => 'نوری',    'username' => 'hoda.n',   'hourly' => 185000, 'leave' => 24],
];

$emps = [];
$allCreated = true;
foreach ($empSpecs as $i => $sp) {
    $res = req('POST', 'admin/employees', [
        'name' => $sp['name'],
        'family' => $sp['family'],
        'username' => $sp['username'],
        'phone' => '0912000000' . $i,
        'national' => '001122334' . $i,
        'hourly' => $sp['hourly'],
        'leave_limit' => $sp['leave'],
    ], $adminToken);
    if ($res['status'] !== 201) {
        $allCreated = false;
        break;
    }
    $emps[] = array_merge($sp, [
        'id' => $res['json']['data']['id'],
        'pair_token' => $res['json']['data']['pair_token'],
        'token' => '',
    ]);
}
assert_ok($allCreated && count($emps) === 10, '05. Create 10 distinct employees');

// 6. جلوگیری از نام کاربری تکراری
$r = req('POST', 'admin/employees', ['name' => 'تکراری', 'username' => 'sara.k'], $adminToken);
assert_ok($r['status'] === 400, '06. Duplicate username rejected');

// 7. اتصال با توکن QR نامعتبر
$r = req('POST', 'employee/pair', ['pair_token' => 'INVALID_TOKEN_123']);
assert_ok($r['status'] === 404, '07. Invalid QR pair token rejected (404)');

// 8. اتصال همه ۱۰ کارمند با کد QR
$allPaired = true;
foreach ($emps as $i => &$e) {
    $r = req('POST', 'employee/pair', [
        'pair_token' => $e['pair_token'],
        'device_id' => 'dev-' . $i,
        'device_name' => 'Test Phone #' . ($i + 1),
    ]);
    if ($r['status'] !== 200 || empty($r['json']['data']['token'])) {
        $allPaired = false;
    } else {
        $e['token'] = $r['json']['data']['token'];
    }
}
unset($e);
assert_ok($allPaired, '08. All 10 employees paired via QR token');

// 9. ایزولاسیون نقش‌ها (Role Isolation)
$r1 = req('GET', 'admin/dashboard', null, $emps[0]['token']);
$r2 = req('GET', 'employee/dashboard', null, $adminToken);
assert_ok($r1['status'] === 403 && $r2['status'] === 403, '09. Role isolation strictly enforced (403)');

// 10. ثبت چهره برای ۹ کارمند اول (کارمند دهم بدون چهره بماند)
$dummyDesc = array_fill(0, 256, 0.0625);
$allFaces = true;
for ($i = 0; $i < 9; $i++) {
    $r = req('POST', "admin/employees/{$emps[$i]['id']}/face", [
        'descriptor' => $dummyDesc,
    ], $adminToken);
    if ($r['status'] !== 200) $allFaces = false;
}
assert_ok($allFaces, '10. Enrolled face descriptors for 9 employees (emp #10 without face)');

// 11. قبل از تعریف وای‌فای شرکت، تردد کارمند مسدود باشد
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => 'AA:BB:CC:DD:EE:FF',
    'face_verified' => true, 'face_score' => 0.92,
], $emps[0]['token']);
assert_ok($r['status'] === 403, '11. Attendance blocked when no office Wi-Fi is defined');

// 12. تعریف ۲ شبکه وای‌فای مجاز شرکت
$n1 = req('POST', 'admin/networks', ['label' => 'دفتر مرکزی', 'ssid' => '"Ravand-Office"', 'bssid' => ''], $adminToken);
$n2 = req('POST', 'admin/networks', ['label' => 'شعبه دوم', 'ssid' => '', 'bssid' => 'a4-2b-8c-11-9f-02'], $adminToken);
assert_ok($n1['status'] === 201 && $n2['status'] === 201, '12. Created 2 office Wi-Fi networks (SSID + MAC normalization)');

// 13. کارمند دهم بدون چهره ثبت‌شده مسدود شود
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.95,
], $emps[9]['token']);
assert_ok($r['status'] === 403, '13. Employee #10 without enrolled face blocked (403)');

// 14. وای‌فای نامجاز مسدود شود
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => 'Home-WiFi', 'wifi_bssid' => '11:22:33:44:55:66',
    'face_verified' => true, 'face_score' => 0.92,
], $emps[0]['token']);
assert_ok($r['status'] === 403, '14. Unauthorized Wi-Fi blocked (403)');

// 15. امتیاز چهره پایین روی سرور مسدود شود
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.42,
], $emps[0]['token']);
assert_ok($r['status'] === 403, '15. Low face match score blocked server-side (403)');

// 16. ورود موفق کارمند #1 با SSID
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => '"Ravand-Office"', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.91,
], $emps[0]['token']);
assert_ok($r['status'] === 201, '16. Emp #1 check-in with quoted SSID + face verified');

// 17. جلوگیری از ورود تکراری کارمند #1
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.92,
], $emps[0]['token']);
assert_ok($r['status'] === 409, '17. Duplicate check-in rejected (409)');

// 18. ورود موفق کارمند #2 با MAC/BSSID نرمال‌شده
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_in', 'wifi_ssid' => '', 'wifi_bssid' => 'A4:2B:8C:11:9F:02',
    'face_verified' => true, 'face_score' => 0.88,
], $emps[1]['token']);
assert_ok($r['status'] === 201, '18. Emp #2 check-in with BSSID match');

// 19. خروج بدون ورود قبلی رد شود
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_out', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.90,
], $emps[2]['token']);
assert_ok($r['status'] === 409, '19. Check-out without check-in rejected (409)');

// 20. خروج موفق کارمند #1
$r = req('POST', 'employee/attendance', [
    'kind' => 'check_out', 'wifi_ssid' => 'Ravand-Office', 'wifi_bssid' => '',
    'face_verified' => true, 'face_score' => 0.93,
], $emps[0]['token']);
assert_ok($r['status'] === 201, '20. Emp #1 check-out success');

// 21. ثبت تردد دستی یک روز کامل (شامل اضافه‌کاری و تأخیر) برای کارمند #3 جهت تست دقیق حقوق
// 09:30 تا 19:30 = 10 ساعت (8 عادی + 2 اضافه‌کاری با ضریب 1.4) + 30 دقیقه تأخیر
req('POST', 'admin/attendance/manual', ['employee_id' => $emps[2]['id'], 'kind' => 'check_in',  'occurred_at' => '2026-12-05 09:30:00'], $adminToken);
$evOut = req('POST', 'admin/attendance/manual', ['employee_id' => $emps[2]['id'], 'kind' => 'check_out', 'occurred_at' => '2026-12-05 18:30:00'], $adminToken);
$evOutId = $evOut['json']['data']['id'] ?? '';
// ویرایش تایم خروج از 18:30 به 19:30
$editRes = req('PUT', "admin/events/$evOutId", ['kind' => 'check_out', 'occurred_at' => '2026-12-05 19:30:00', 'note' => 'اصلاح توسط مدیر'], $adminToken);
assert_ok($editRes['status'] === 200, '21. Admin manual attendance + edit event time');

// ثبت مأموریت برای کارمند #3
req('POST', 'admin/attendance/manual', ['employee_id' => $emps[2]['id'], 'kind' => 'mission', 'occurred_at' => '2026-12-06 09:00:00', 'note' => 'مأموریت خارج از شهر'], $adminToken);

// 22. تست محاسبه دقیق حقوق دوره ماهانه (با ضریب اضافه‌کاری ۱.۴ و تأخیر)
$payRes = req('GET', 'admin/payroll', null, $adminToken, ['starts_on' => '2026-12-01', 'ends_on' => '2026-12-31']);
$emp3Row = null;
foreach ($payRes['json']['data']['rows'] ?? [] as $row) {
    if ($row['employee_id'] === $emps[2]['id']) $emp3Row = $row;
}
// کارمند #3 نرخ 220000: 8 * 220000 + 2 * 220000 * 1.4 = 1,760,000 + 616,000 = 2,376,000
assert_ok(
    $emp3Row !== null
    && abs($emp3Row['worked_hours'] - 10.0) < 0.01
    && abs($emp3Row['regular_hours'] - 8.0) < 0.01
    && abs($emp3Row['overtime_hours'] - 2.0) < 0.01
    && $emp3Row['late_days'] === 1
    && $emp3Row['late_minutes'] === 30
    && $emp3Row['mission_days'] === 1
    && $emp3Row['estimated_pay'] === 2376000,
    '22. Payroll exact math (regular + 1.4x overtime + late + mission)',
    json_encode($emp3Row, JSON_UNESCAPED_UNICODE)
);

// 23. درخواست مرخصی + جلوگیری از تکراری + تأیید خودکار مدیر
$lr1 = req('POST', 'employee/leave-requests', ['leave_date' => '2026-12-10', 'reason' => 'پزشک'], $emps[2]['token']);
$lrDup = req('POST', 'employee/leave-requests', ['leave_date' => '2026-12-10', 'reason' => 'تکراری'], $emps[2]['token']);
$lrId = $lr1['json']['data']['id'] ?? '';
$dec = req('POST', "admin/leave-requests/$lrId/decide", ['decision' => 'approved'], $adminToken);
$payAfter = req('GET', 'admin/payroll', null, $adminToken, ['starts_on' => '2026-12-01', 'ends_on' => '2026-12-31']);
$emp3LeaveDays = 0;
foreach ($payAfter['json']['data']['rows'] ?? [] as $row) {
    if ($row['employee_id'] === $emps[2]['id']) $emp3LeaveDays = $row['leave_days'];
}
assert_ok(
    $lr1['status'] === 201 && $lrDup['status'] === 409 && $dec['status'] === 200 && $emp3LeaveDays === 1,
    '23. Leave request + duplicate guard (409) + auto-register on approve'
);

// 24. غیرفعال‌سازی موقت کارمند #5 -> توکن فوراً باطل شود
$tog = req('POST', "admin/employees/{$emps[4]['id']}/toggle-active", [], $adminToken);
$chkEmp5 = req('GET', 'employee/dashboard', null, $emps[4]['token']);
$togBack = req('POST', "admin/employees/{$emps[4]['id']}/toggle-active", [], $adminToken);
assert_ok(
    $tog['json']['data']['is_active'] === false && $chkEmp5['status'] === 401 && $togBack['json']['data']['is_active'] === true,
    '24. Employee soft suspend immediately revokes token & reactivates cleanly'
);

// 25. تولید مجدد QR برای کارمند #6 -> توکن قبلی باطل شود
$regen = req('POST', "admin/employees/{$emps[5]['id']}/qr", [], $adminToken);
$oldChk = req('GET', 'employee/dashboard', null, $emps[5]['token']);
assert_ok($regen['status'] === 200 && $oldChk['status'] === 401, '25. Regenerate QR revokes old employee session');

// 26. خروج خودکار شیفت‌های باز مانده از روز قبل
req('POST', 'admin/attendance/manual', ['employee_id' => $emps[6]['id'], 'kind' => 'check_in', 'occurred_at' => '2026-12-01 08:30:00'], $adminToken);
$ac = req('POST', 'admin/auto-checkout', [], $adminToken);
assert_ok($ac['status'] === 200 && ($ac['json']['data']['closed_count'] ?? 0) >= 1, '26. Auto check-out closes forgotten open shifts from previous days');

// 27. خروجی اکسل CSV فارسی با BOM
$csvRes = req('GET', 'admin/export-csv', null, $adminToken, ['starts_on' => '2026-12-01', 'ends_on' => '2026-12-31']);
$hasBom = substr($csvRes['raw'], 0, 3) === "\xEF\xBB\xBF";
$hasAll = strpos($csvRes['raw'], 'sara.k') !== false && strpos($csvRes['raw'], 'hoda.n') !== false;
assert_ok($csvRes['status'] === 200 && $hasBom && $hasAll, '27. Persian Excel CSV export with UTF-8 BOM & all 10 employees');

// 28. بررسی لاگ امنیتی (Audit Logs)
$aud = req('GET', 'admin/audit-logs', null, $adminToken);
assert_ok($aud['status'] === 200 && count($aud['json']['data'] ?? []) >= 3, '28. Audit logs captured admin actions');

// 29. تغییر رمز مدیر
$badPass = req('PUT', 'admin/settings', ['current_admin_password' => 'wrong', 'admin_password' => 'NewPass123!'], $adminToken);
$okPass = req('PUT', 'admin/settings', ['current_admin_password' => 'admin', 'admin_password' => 'NewPass123!'], $adminToken);
$newLogin = req('POST', 'admin/login', ['username' => 'admin', 'password' => 'NewPass123!']);
assert_ok($badPass['status'] === 400 && $okPass['status'] === 200 && $newLogin['status'] === 200, '29. Admin password change verification');

// 30. محافظت Brute-Force روی ورود مدیر (429 بعد از ۱۰ تلاش ناموفق)
$got429 = false;
for ($i = 0; $i < 12; $i++) {
    $bf = req('POST', 'admin/login', ['username' => 'admin', 'password' => 'bad_' . $i]);
    if ($bf['status'] === 429) {
        $got429 = true;
        break;
    }
}
assert_ok($got429, '30. Admin login brute-force rate limit triggers HTTP 429');

// پاک‌سازی
proc_terminate($proc);
proc_close($proc);
@unlink($tmpDb);
@unlink($tmpDb . '-wal');
@unlink($tmpDb . '-shm');

echo "\n=== نتیجه نهایی: $passed موفق | $failed ناموفق ===\n";
if ($failed > 0) {
    foreach ($failures as $f) echo "$f\n";
    exit(1);
}
echo "ALL 30 END-TO-END TESTS PASSED!\n";
