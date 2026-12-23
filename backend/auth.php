<?php
/**
 * مدیریت توکن و احراز هویت مدیر و نیرو
 */

require_once __DIR__ . '/db.php';
require_once __DIR__ . '/helpers.php';

function get_bearer_token(): ?string {
    $headers = [];
    if (function_exists('getallheaders')) {
        $headers = getallheaders();
    }
    $authHeader = $headers['Authorization']
        ?? $headers['authorization']
        ?? $_SERVER['HTTP_AUTHORIZATION']
        ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
        ?? '';

    if (preg_match('/Bearer\s+(\S+)/i', $authHeader, $m)) {
        return trim($m[1]);
    }
    if (!empty($_GET['token'])) {
        return trim($_GET['token']);
    }
    return null;
}

function issue_token(PDO $pdo, string $userId, string $role, ?string $deviceName = null): string {
    $token = gen_token(28);
    $now = date('Y-m-d H:i:s');
    $stmt = $pdo->prepare(
        'INSERT INTO api_tokens (token, user_id, role, device_name, created_at, last_used_at)
         VALUES (?, ?, ?, ?, ?, ?)'
    );
    $stmt->execute([$token, $userId, $role, $deviceName, $now, $now]);
    return $token;
}

function require_auth(PDO $pdo, ?string $requiredRole = null): array {
    $token = get_bearer_token();
    if (!$token) {
        json_err('دسترسی غیرمجاز: توکن ارسال نشده است.', 401);
    }

    $stmt = $pdo->prepare('SELECT token, user_id, role, device_name FROM api_tokens WHERE token = ? LIMIT 1');
    $stmt->execute([$token]);
    $row = $stmt->fetch();
    if (!$row) {
        json_err('نشست شما منقضی شده یا نامعتبر است. لطفاً مجدداً وارد شوید.', 401);
    }

    if ($requiredRole !== null && $row['role'] !== $requiredRole) {
        json_err('شما اجازه دسترسی به این بخش را ندارید.', 403);
    }

    $upd = $pdo->prepare('UPDATE api_tokens SET last_used_at = ? WHERE token = ?');
    $upd->execute([date('Y-m-d H:i:s'), $token]);

    return $row;
}
