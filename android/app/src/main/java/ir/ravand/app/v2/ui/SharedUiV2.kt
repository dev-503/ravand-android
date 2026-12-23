package ir.ravand.app.v2.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

fun fmtNum(value: Number, decimals: Int = 1): String {
    val nf = NumberFormat.getNumberInstance(Locale("fa", "IR"))
    nf.maximumFractionDigits = decimals
    nf.minimumFractionDigits = 0
    return nf.format(value)
}

fun kindLabel(kind: String): String = when (kind) {
    "check_in" -> "ورود"
    "check_out" -> "خروج"
    "leave", "leave_start" -> "مرخصی"
    "mission" -> "مأموریت"
    "auto_checkout" -> "خروج خودکار"
    else -> kind
}

fun kindColor(kind: String): Color = when (kind) {
    "check_in" -> Color(0xFF1F9A6E)
    "check_out", "auto_checkout" -> Color(0xFF6B7B77)
    "leave", "leave_start" -> Color(0xFFD97706)
    "mission" -> Color(0xFF3B61C7)
    else -> Color(0xFF556461)
}

@Composable
fun statusBadgeColors(status: String): Pair<Color, Color> {
    val t = ir.ravand.app.ui.LocalRavandTokens.current
    return when (status) {
        "حاضر", "approved" -> t.successBg to t.successFg
        "مرخصی", "pending" -> t.warningBg to t.warningFg
        "مأموریت" -> t.infoBg to t.infoFg
        "rejected" -> t.dangerBg to t.dangerFg
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFFDFF3EB)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@Composable
fun StatusPill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun AvatarCircle(initials: String, colorHex: String, sizeDp: Int = 42) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(parseHexColor(colorHex)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.ifBlank { "؟" },
            color = Color(0xFF1E3A30),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
fun StatTile(title: String, value: String, subtitle: String = "", modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(KashiA11y.CardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ToastBanner(message: String?, isError: Boolean = false, onDismiss: () -> Unit) {
    LaunchedEffect(message) {
        if (message != null) {
            delay(3200)
            onDismiss()
        }
    }
    Box(
        modifier = Modifier.fillMaxSize().padding(bottom = 84.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(visible = message != null, enter = fadeIn(), exit = fadeOut()) {
            Surface(
                modifier = Modifier.a11yLiveStatus(message ?: "", assertive = isError),
                color = if (isError) Color(0xFFB91C1C) else Color(0xFF1B2B26),
                shape = RoundedCornerShape(KashiA11y.ButtonCorner),
                shadowElevation = 6.dp,
            ) {
                Text(
                    text = message ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }
}
