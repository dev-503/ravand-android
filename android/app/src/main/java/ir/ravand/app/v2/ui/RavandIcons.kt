package ir.ravand.app.v2.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * سیستم آیکون اختصاصی رَوَند — طراحی‌شده بر اساس مستندات Kashi Design System (@kashi-ui/icons):
 * - گوشه‌های پیوسته و نرم (Squircle)
 * - ضخامت خط یکنواخت 1.6 روی شبکه 24dp (معادل 1.5 روی شبکه 20px در کاشی)
 * - انتهای خطوط و اتصالات گرد (Round Cap & Join)
 * - نسخه Light (خطی) برای حالت عادی و Bold (توپر) برای تب‌های فعال
 */
object RavandIcons {

    private fun kashiVector(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
    }

    private val stroke = SolidColor(Color.Black)
    private const val SW = 1.65f

    // ─── پیشخوان (Dashboard / Category) ───
    val Dashboard: ImageVector by lazy {
        kashiVector("kashi_dashboard_light") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 3f); lineTo(9f, 3f); curveTo(10.1f, 3f, 11f, 3.9f, 11f, 5f); lineTo(11f, 9f); curveTo(11f, 10.1f, 10.1f, 11f, 9f, 11f); lineTo(5f, 11f); curveTo(3.9f, 11f, 3f, 10.1f, 3f, 9f); lineTo(3f, 5f); curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f); close()
                moveTo(15f, 3f); lineTo(19f, 3f); curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f); lineTo(21f, 9f); curveTo(21f, 10.1f, 20.1f, 11f, 19f, 11f); lineTo(15f, 11f); curveTo(13.9f, 11f, 13f, 10.1f, 13f, 9f); lineTo(13f, 5f); curveTo(13f, 3.9f, 13.9f, 3f, 15f, 3f); close()
                moveTo(5f, 13f); lineTo(9f, 13f); curveTo(10.1f, 13f, 11f, 13.9f, 11f, 15f); lineTo(11f, 19f); curveTo(11f, 20.1f, 10.1f, 21f, 9f, 21f); lineTo(5f, 21f); curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f); lineTo(3f, 15f); curveTo(3f, 13.9f, 3.9f, 13f, 5f, 13f); close()
                moveTo(15f, 13f); lineTo(19f, 13f); curveTo(20.1f, 13f, 21f, 13.9f, 21f, 15f); lineTo(21f, 19f); curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f); lineTo(15f, 21f); curveTo(13.9f, 21f, 13f, 20.1f, 13f, 19f); lineTo(13f, 15f); curveTo(13f, 13.9f, 13.9f, 13f, 15f, 13f); close()
            }
        }
    }

    val DashboardBold: ImageVector by lazy {
        kashiVector("kashi_dashboard_bold") {
            path(fill = stroke, pathFillType = PathFillType.NonZero) {
                moveTo(5f, 3f); lineTo(9f, 3f); curveTo(10.1f, 3f, 11f, 3.9f, 11f, 5f); lineTo(11f, 9f); curveTo(11f, 10.1f, 10.1f, 11f, 9f, 11f); lineTo(5f, 11f); curveTo(3.9f, 11f, 3f, 10.1f, 3f, 9f); lineTo(3f, 5f); curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f); close()
                moveTo(15f, 3f); lineTo(19f, 3f); curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f); lineTo(21f, 9f); curveTo(21f, 10.1f, 20.1f, 11f, 19f, 11f); lineTo(15f, 11f); curveTo(13.9f, 11f, 13f, 10.1f, 13f, 9f); lineTo(13f, 5f); curveTo(13f, 3.9f, 13.9f, 3f, 15f, 3f); close()
                moveTo(5f, 13f); lineTo(9f, 13f); curveTo(10.1f, 13f, 11f, 13.9f, 11f, 15f); lineTo(11f, 19f); curveTo(11f, 20.1f, 10.1f, 21f, 9f, 21f); lineTo(5f, 21f); curveTo(3.9f, 21f, 3f, 20.1f, 3f, 19f); lineTo(3f, 15f); curveTo(3f, 13.9f, 3.9f, 13f, 5f, 13f); close()
                moveTo(15f, 13f); lineTo(19f, 13f); curveTo(20.1f, 13f, 21f, 13.9f, 21f, 15f); lineTo(21f, 19f); curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f); lineTo(15f, 21f); curveTo(13.9f, 21f, 13f, 20.1f, 13f, 19f); lineTo(13f, 15f); curveTo(13f, 13.9f, 13.9f, 13f, 15f, 13f); close()
            }
        }
    }

    // ─── پرسنل (People) ───
    val Employees: ImageVector by lazy {
        kashiVector("kashi_people_light") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                // سر نفر اول
                moveTo(9f, 11f)
                curveTo(10.93f, 11f, 12.5f, 9.43f, 12.5f, 7.5f)
                curveTo(12.5f, 5.57f, 10.93f, 4f, 9f, 4f)
                curveTo(7.07f, 4f, 5.5f, 5.57f, 5.5f, 7.5f)
                curveTo(5.5f, 9.43f, 7.07f, 11f, 9f, 11f); close()
                // شانه نفر اول
                moveTo(3f, 20f)
                curveTo(3f, 16.69f, 5.69f, 14f, 9f, 14f)
                curveTo(12.31f, 14f, 15f, 16.69f, 15f, 20f)
                // نفر دوم
                moveTo(16f, 5f)
                curveTo(17.66f, 5f, 19f, 6.34f, 19f, 8f)
                curveTo(19f, 9.66f, 17.66f, 11f, 16f, 11f)
                moveTo(21f, 20f)
                curveTo(21f, 17.24f, 19.2f, 14.9f, 16.7f, 14.1f)
            }
        }
    }

    val EmployeesBold: ImageVector by lazy {
        kashiVector("kashi_people_bold") {
            path(fill = stroke) {
                moveTo(9f, 11f)
                curveTo(11.07f, 11f, 12.75f, 9.32f, 12.75f, 7.25f)
                curveTo(12.75f, 5.18f, 11.07f, 3.5f, 9f, 3.5f)
                curveTo(6.93f, 3.5f, 5.25f, 5.18f, 5.25f, 7.25f)
                curveTo(5.25f, 9.32f, 6.93f, 11f, 9f, 11f); close()
                moveTo(9f, 13.5f)
                curveTo(5.3f, 13.5f, 2.5f, 16f, 2.5f, 19.3f)
                curveTo(2.5f, 20.1f, 3.1f, 20.5f, 3.8f, 20.5f)
                lineTo(14.2f, 20.5f)
                curveTo(14.9f, 20.5f, 15.5f, 20.1f, 15.5f, 19.3f)
                curveTo(15.5f, 16f, 12.7f, 13.5f, 9f, 13.5f); close()
            }
            path(fill = SolidColor(Color.Black.copy(alpha = 0.55f))) {
                moveTo(16.2f, 11.2f)
                curveTo(17.9f, 11.2f, 19.2f, 9.8f, 19.2f, 8.2f)
                curveTo(19.2f, 6.5f, 17.9f, 5.2f, 16.2f, 5.2f)
                curveTo(15.4f, 5.2f, 14.8f, 5.5f, 14.3f, 5.9f)
                curveTo(14.7f, 6.7f, 14.7f, 7.8f, 14.3f, 8.8f)
                curveTo(14.8f, 10.2f, 15.5f, 11.2f, 16.2f, 11.2f); close()
                moveTo(17.1f, 14.1f)
                curveTo(17.1f, 14.1f, 17.5f, 15.5f, 17.5f, 19.3f)
                lineTo(20.6f, 19.3f)
                curveTo(21.2f, 19.3f, 21.6f, 18.8f, 21.6f, 18.1f)
                curveTo(21.6f, 15.9f, 19.6f, 14.4f, 17.1f, 14.1f); close()
            }
        }
    }

    // ─── درخواست‌ها (Document / Requests) ───
    val Requests: ImageVector by lazy {
        kashiVector("kashi_requests_light") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 3f); lineTo(17f, 3f); curveTo(19.2f, 3f, 20f, 4.2f, 20f, 6f); lineTo(20f, 18f); curveTo(20f, 19.8f, 19.2f, 21f, 17f, 21f); lineTo(7f, 21f); curveTo(4.8f, 21f, 4f, 19.8f, 4f, 18f); lineTo(4f, 6f); curveTo(4f, 4.2f, 4.8f, 3f, 7f, 3f); close()
                moveTo(8f, 8.5f); lineTo(16f, 8.5f)
                moveTo(8f, 12.5f); lineTo(16f, 12.5f)
                moveTo(8f, 16.5f); lineTo(12.5f, 16.5f)
            }
        }
    }

    val RequestsBold: ImageVector by lazy {
        kashiVector("kashi_requests_bold") {
            path(fill = SolidColor(Color.Black.copy(alpha = 0.2f))) {
                moveTo(7f, 3f); lineTo(17f, 3f); curveTo(19.2f, 3f, 20f, 4.2f, 20f, 6f); lineTo(20f, 18f); curveTo(20f, 19.8f, 19.2f, 21f, 17f, 21f); lineTo(7f, 21f); curveTo(4.8f, 21f, 4f, 19.8f, 4f, 18f); lineTo(4f, 6f); curveTo(4f, 4.2f, 4.8f, 3f, 7f, 3f); close()
            }
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(8f, 8.5f); lineTo(16f, 8.5f)
                moveTo(8f, 12.5f); lineTo(16f, 12.5f)
                moveTo(8f, 16.5f); lineTo(12.5f, 16.5f)
            }
        }
    }

    // ─── گزارش ماهانه (Chart) ───
    val Monthly: ImageVector by lazy {
        kashiVector("kashi_monthly_light") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 20f); lineTo(20f, 20f)
                moveTo(7f, 16f); lineTo(7f, 11f)
                moveTo(12f, 16f); lineTo(12f, 6f)
                moveTo(17f, 16f); lineTo(17f, 9f)
            }
        }
    }

    // ─── تنظیمات (Settings Sliders) ───
    val Settings: ImageVector by lazy {
        kashiVector("kashi_settings_light") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); lineTo(13f, 7f)
                moveTo(17f, 7f); lineTo(20f, 7f)
                moveTo(15f, 9f); curveTo(16.1f, 9f, 17f, 8.1f, 17f, 7f); curveTo(17f, 5.9f, 16.1f, 5f, 15f, 5f); curveTo(13.9f, 5f, 13f, 5.9f, 13f, 7f); curveTo(13f, 8.1f, 13.9f, 9f, 15f, 9f); close()
                moveTo(4f, 17f); lineTo(7f, 17f)
                moveTo(11f, 17f); lineTo(20f, 17f)
                moveTo(9f, 19f); curveTo(10.1f, 19f, 11f, 18.1f, 11f, 17f); curveTo(11f, 15.9f, 10.1f, 15f, 9f, 15f); curveTo(7.9f, 15f, 7f, 15.9f, 7f, 17f); curveTo(7f, 18.1f, 7.9f, 19f, 9f, 19f); close()
            }
        }
    }

    // ─── افزودن و عملیات پایه ───
    val Add: ImageVector by lazy {
        kashiVector("kashi_add") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val AddPerson: ImageVector by lazy {
        kashiVector("kashi_add_person") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 11f); curveTo(11.43f, 11f, 13f, 9.43f, 13f, 7.5f); curveTo(13f, 5.57f, 11.43f, 4f, 9.5f, 4f); curveTo(7.57f, 4f, 6f, 5.57f, 6f, 7.5f); curveTo(6f, 9.43f, 7.57f, 11f, 9.5f, 11f); close()
                moveTo(3f, 20f); curveTo(3f, 16.7f, 5.9f, 14f, 9.5f, 14f); curveTo(12f, 14f, 14.2f, 15.3f, 15.2f, 17.2f)
                moveTo(19f, 8f); lineTo(19f, 14f)
                moveTo(16f, 11f); lineTo(22f, 11f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        kashiVector("kashi_edit") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13.26f, 4.6f); lineTo(5.05f, 12.81f); curveTo(4.74f, 13.12f, 4.44f, 13.73f, 4.38f, 14.17f); lineTo(3.93f, 17.32f); curveTo(3.77f, 18.44f, 4.56f, 19.23f, 5.68f, 19.07f); lineTo(8.83f, 18.62f); curveTo(9.27f, 18.56f, 9.88f, 18.26f, 10.19f, 17.95f); lineTo(18.4f, 9.74f); curveTo(19.82f, 8.32f, 20.49f, 6.67f, 18.4f, 4.58f); curveTo(16.33f, 2.51f, 14.68f, 3.18f, 13.26f, 4.6f); close()
                moveTo(11.89f, 6.05f); curveTo(12.5f, 8.25f, 14.25f, 10f, 16.45f, 10.61f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        kashiVector("kashi_trash") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(21f, 6f); lineTo(3f, 6f)
                moveTo(9f, 6f); lineTo(9f, 4f); curveTo(9f, 3.4f, 9.4f, 3f, 10f, 3f); lineTo(14f, 3f); curveTo(14.6f, 3f, 15f, 3.4f, 15f, 4f); lineTo(15f, 6f)
                moveTo(18f, 6f); lineTo(17.3f, 18.5f); curveTo(17.2f, 19.9f, 16.1f, 21f, 14.7f, 21f); lineTo(9.3f, 21f); curveTo(7.9f, 21f, 6.8f, 19.9f, 6.7f, 18.5f); lineTo(6f, 6f)
                moveTo(10f, 11f); lineTo(10f, 16f)
                moveTo(14f, 11f); lineTo(14f, 16f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        kashiVector("kashi_refresh") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 11f); curveTo(19.5f, 6.9f, 16.1f, 4f, 12f, 4f); curveTo(9f, 4f, 6.3f, 5.6f, 5f, 8f)
                moveTo(4f, 13f); curveTo(4.5f, 17.1f, 7.9f, 20f, 12f, 20f); curveTo(15f, 20f, 17.7f, 18.4f, 19f, 16f)
                moveTo(19f, 4f); lineTo(19f, 8f); lineTo(15f, 8f)
                moveTo(5f, 20f); lineTo(5f, 16f); lineTo(9f, 16f)
            }
        }
    }

    val Logout: ImageVector by lazy {
        kashiVector("kashi_logout") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 20f); lineTo(18f, 20f); curveTo(19.7f, 20f, 21f, 18.7f, 21f, 17f); lineTo(21f, 7f); curveTo(21f, 5.3f, 19.7f, 4f, 18f, 4f); lineTo(15f, 4f)
                moveTo(10f, 17f); lineTo(15f, 12f); lineTo(10f, 7f)
                moveTo(15f, 12f); lineTo(3f, 12f)
            }
        }
    }

    val Search: ImageVector by lazy {
        kashiVector("kashi_search") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(11f, 19f); curveTo(15.4f, 19f, 19f, 15.4f, 19f, 11f); curveTo(19f, 6.6f, 15.4f, 3f, 11f, 3f); curveTo(6.6f, 3f, 3f, 6.6f, 3f, 11f); curveTo(3f, 15.4f, 6.6f, 19f, 11f, 19f); close()
                moveTo(21f, 21f); lineTo(16.65f, 16.65f)
            }
        }
    }

    val Close: ImageVector by lazy {
        kashiVector("kashi_close") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    // ─── QR و چهره ───
    val QrCode: ImageVector by lazy {
        kashiVector("kashi_qr") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 14f); lineTo(17f, 14f); lineTo(17f, 17f)
                moveTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f)
            }
        }
    }

    val QrScan: ImageVector by lazy {
        kashiVector("kashi_qr_scan") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 8f); lineTo(3f, 6f); curveTo(3f, 4.3f, 4.3f, 3f, 6f, 3f); lineTo(8f, 3f)
                moveTo(16f, 3f); lineTo(18f, 3f); curveTo(19.7f, 3f, 21f, 4.3f, 21f, 6f); lineTo(21f, 8f)
                moveTo(21f, 16f); lineTo(21f, 18f); curveTo(21f, 19.7f, 19.7f, 21f, 18f, 21f); lineTo(16f, 21f)
                moveTo(8f, 21f); lineTo(6f, 21f); curveTo(4.3f, 21f, 3f, 19.7f, 3f, 18f); lineTo(3f, 16f)
                moveTo(7f, 12f); lineTo(17f, 12f)
            }
        }
    }

    val Face: ImageVector by lazy {
        kashiVector("kashi_face") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8f); lineTo(4f, 6f); curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f); lineTo(8f, 4f)
                moveTo(16f, 4f); lineTo(18f, 4f); curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f); lineTo(20f, 8f)
                moveTo(20f, 16f); lineTo(20f, 18f); curveTo(20f, 19.1f, 19.1f, 20f, 18f, 20f); lineTo(16f, 20f)
                moveTo(8f, 20f); lineTo(6f, 20f); curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f); lineTo(4f, 16f)
                moveTo(9f, 10f); lineTo(9f, 10.5f)
                moveTo(15f, 10f); lineTo(15f, 10.5f)
                moveTo(9f, 15f); curveTo(10f, 16.2f, 14f, 16.2f, 15f, 15f)
            }
        }
    }

    val Camera: ImageVector by lazy {
        kashiVector("kashi_camera") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5f); lineTo(15f, 5f); lineTo(16.5f, 8f); lineTo(20f, 8f); curveTo(21.1f, 8f, 22f, 8.9f, 22f, 10f); lineTo(22f, 18f); curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f); lineTo(4f, 20f); curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f); lineTo(2f, 10f); curveTo(2f, 8.9f, 2.9f, 8f, 4f, 8f); close()
                moveTo(12f, 17f); curveTo(13.9f, 17f, 15.5f, 15.4f, 15.5f, 13.5f); curveTo(15.5f, 11.6f, 13.9f, 10f, 12f, 10f); curveTo(10.1f, 10f, 8.5f, 11.6f, 8.5f, 13.5f); curveTo(8.5f, 15.4f, 10.1f, 17f, 12f, 17f); close()
            }
        }
    }

    val CameraSwitch: ImageVector by lazy { Refresh }

    // ─── وای‌فای ───
    val Wifi: ImageVector by lazy {
        kashiVector("kashi_wifi") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2f, 8.8f); curveTo(7.5f, 3.8f, 16.5f, 3.8f, 22f, 8.8f)
                moveTo(5.5f, 12.6f); curveTo(9.2f, 9.2f, 14.8f, 9.2f, 18.5f, 12.6f)
                moveTo(9f, 16.4f); curveTo(10.7f, 14.8f, 13.3f, 14.8f, 15f, 16.4f)
                moveTo(12f, 19.6f); lineTo(12.01f, 19.6f)
            }
        }
    }

    val WifiOff: ImageVector by lazy {
        kashiVector("kashi_wifi_off") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2f, 8.8f); curveTo(5f, 6.1f, 8.8f, 5f, 12.5f, 5.1f)
                moveTo(17.2f, 6.1f); curveTo(19f, 6.8f, 20.6f, 7.7f, 22f, 8.8f)
                moveTo(5.5f, 12.6f); curveTo(7.4f, 10.9f, 9.6f, 10.1f, 12f, 10.1f)
                moveTo(9f, 16.4f); curveTo(10.7f, 14.8f, 13.3f, 14.8f, 15f, 16.4f)
                moveTo(4f, 4f); lineTo(20f, 20f)
            }
        }
    }

    val WifiDetect: ImageVector by lazy { Wifi }

    // ─── زمان و تقویم ───
    val Clock: ImageVector by lazy {
        kashiVector("kashi_clock") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 21f); curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f); curveTo(21f, 7.03f, 16.97f, 3f, 12f, 3f); curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f); curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f); close()
                moveTo(12f, 7.5f); lineTo(12f, 12.5f); lineTo(15.5f, 14.5f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        kashiVector("kashi_calendar") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 5f); lineTo(18f, 5f); curveTo(19.7f, 5f, 21f, 6.3f, 21f, 8f); lineTo(21f, 18f); curveTo(21f, 19.7f, 19.7f, 21f, 18f, 21f); lineTo(6f, 21f); curveTo(4.3f, 21f, 3f, 19.7f, 3f, 18f); lineTo(3f, 8f); curveTo(3f, 6.3f, 4.3f, 5f, 6f, 5f); close()
                moveTo(8f, 3f); lineTo(8f, 6f)
                moveTo(16f, 3f); lineTo(16f, 6f)
                moveTo(3f, 10f); lineTo(21f, 10f)
                moveTo(8f, 14.5f); lineTo(10f, 14.5f)
                moveTo(14f, 14.5f); lineTo(16f, 14.5f)
            }
        }
    }

    val Leave: ImageVector by lazy { Calendar }

    val Notification: ImageVector by lazy {
        kashiVector("kashi_bell") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); curveTo(8.7f, 3f, 6f, 5.7f, 6f, 9f); lineTo(6f, 14f); lineTo(4f, 17f); lineTo(20f, 17f); lineTo(18f, 14f); lineTo(18f, 9f); curveTo(18f, 5.7f, 15.3f, 3f, 12f, 3f); close()
                moveTo(9.5f, 19.5f); curveTo(10.1f, 20.4f, 11f, 21f, 12f, 21f); curveTo(13f, 21f, 13.9f, 20.4f, 14.5f, 19.5f)
            }
        }
    }

    val Export: ImageVector by lazy {
        kashiVector("kashi_export") {
            path(stroke = stroke, strokeLineWidth = SW, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(12f, 15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
                moveTo(4f, 17f); lineTo(4f, 18.5f); curveTo(4f, 19.9f, 5.1f, 21f, 6.5f, 21f); lineTo(17.5f, 21f); curveTo(18.9f, 21f, 20f, 19.9f, 20f, 18.5f); lineTo(20f, 17f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        kashiVector("kashi_chevron_right") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        kashiVector("kashi_chevron_left") {
            path(stroke = stroke, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(14.5f, 6f); lineTo(8.5f, 12f); lineTo(14.5f, 18f)
            }
        }
    }
}
