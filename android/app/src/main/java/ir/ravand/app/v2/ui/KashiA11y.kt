package ir.ravand.app.v2.ui

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * استانداردهای موبایل و دسترس‌پذیری رَوَند (بر اساس Kashi Mobile & Accessibility Guidelines / WCAG 2.1 AA)
 */
object KashiA11y {
    /** حداقل اندازه ناحیه لمس استاندارد موبایل و TalkBack */
    val MinTouchTarget = 48.dp

    /** فاصله ایمن افقی موبایل */
    val ScreenHorizontalPadding = 16.dp

    /** شعاع گوشه‌های پیوسته (Squircle-friendly) */
    val CardCorner = 16.dp
    val ButtonCorner = 14.dp
}

/** اعمال حداقل ناحیه لمس 48x48dp */
fun Modifier.minTouchTarget(): Modifier =
    this.sizeIn(minWidth = KashiA11y.MinTouchTarget, minHeight = KashiA11y.MinTouchTarget)

/** علامت‌گذاری عنوان بخش برای ناوبری صفحه‌خوان TalkBack */
fun Modifier.a11yHeading(): Modifier =
    this.semantics { heading() }

/** اعلام زنده تغییرات وضعیت (مثل پیام‌های Toast یا تغییر وضعیت وای‌فای) */
fun Modifier.a11yLiveStatus(description: String, assertive: Boolean = false): Modifier =
    this.semantics {
        liveRegion = if (assertive) LiveRegionMode.Assertive else LiveRegionMode.Polite
        contentDescription = description
    }

/** تعریف واضح نقش و وضعیت دکمه‌ها برای صفحه‌خوان */
fun Modifier.a11yButton(label: String, state: String? = null): Modifier =
    this.semantics {
        role = Role.Button
        contentDescription = label
        if (!state.isNullOrBlank()) stateDescription = state
    }
