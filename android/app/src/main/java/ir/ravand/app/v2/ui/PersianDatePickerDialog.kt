package ir.ravand.app.v2.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * انتخابگر تاریخ کامل هجری شمسی (الهام‌گرفته از Kashi Persian Date Picker)
 * با انتخابگر ماه‌ها (فروردین تا اسفند)، تغییر سال، نمایش روز هفته و دکمه «امروز»
 */
@Composable
fun PersianDatePickerDialog(
    initialIsoDate: String,
    title: String = "انتخاب تاریخ شمسی",
    onDismiss: () -> Unit,
    onDateSelected: (JalaliDate) -> Unit,
) {
    val today = remember { JalaliCalendar.today() }
    val initial = remember(initialIsoDate) { JalaliCalendar.parseGregorianIso(initialIsoDate) ?: today }

    var viewYear by remember { mutableIntStateOf(initial.year) }
    var viewMonth by remember { mutableIntStateOf(initial.month) }
    var selected by remember { mutableStateOf(initial) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val daysCount = JalaliCalendar.daysInMonth(viewYear, viewMonth)
    val startWeekday = JalaliCalendar.weekdayOf(viewYear, viewMonth, 1) // 0=شنبه

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Icon(RavandIcons.Calendar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // نوار انتخاب سال و ماه
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (viewMonth == 1) { viewMonth = 12; viewYear-- } else viewMonth--
                    }) {
                        Icon(RavandIcons.ChevronRight, contentDescription = "ماه قبل")
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { showMonthPicker = !showMonthPicker },
                    ) {
                        Text(
                            "${JalaliCalendar.monthName(viewMonth)} ${toPersianDigits(viewYear.toString())}",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    IconButton(onClick = {
                        if (viewMonth == 12) { viewMonth = 1; viewYear++ } else viewMonth++
                    }) {
                        Icon(RavandIcons.ChevronLeft, contentDescription = "ماه بعد")
                    }
                }

                if (showMonthPicker) {
                    // شبکه انتخاب ۱۲ ماه شمسی
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0 until 4) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (col in 0 until 3) {
                                    val m = row * 3 + col + 1
                                    val isCur = m == viewMonth
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { viewMonth = m; showMonthPicker = false },
                                        color = if (isCur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            JalaliCalendar.monthName(m),
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            textAlign = TextAlign.Center,
                                            color = if (isCur) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // سرستون روزهای هفته
                    Row(Modifier.fillMaxWidth()) {
                        JalaliCalendar.WEEKDAYS_SHORT.forEach { d ->
                            Text(
                                d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    // شبکه روزهای ماه
                    val totalCells = startWeekday + daysCount
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 0 until rows) {
                            Row(Modifier.fillMaxWidth()) {
                                for (c in 0 until 7) {
                                    val idx = r * 7 + c
                                    val day = idx - startWeekday + 1
                                    if (day in 1..daysCount) {
                                        val isSel = selected.year == viewYear && selected.month == viewMonth && selected.day == day
                                        val isToday = today.year == viewYear && today.month == viewMonth && today.day == day
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .minTouchTarget()
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSel -> MaterialTheme.colorScheme.primary
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .then(
                                                    if (isToday && !isSel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                    else Modifier
                                                )
                                                .a11yButton(
                                                    label = "${toPersianDigits(day.toString())} ${JalaliCalendar.monthName(viewMonth)} ${toPersianDigits(viewYear.toString())}",
                                                    state = when {
                                                        isSel -> "انتخاب شده"
                                                        isToday -> "امروز"
                                                        else -> null
                                                    },
                                                )
                                                .clickable { selected = JalaliDate(viewYear, viewMonth, day) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                toPersianDigits(day.toString()),
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium,
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // نمایش تاریخ انتخاب‌شده + دکمه امروز
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        selected.toPersianFull(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = {
                        viewYear = today.year
                        viewMonth = today.month
                        selected = today
                        showMonthPicker = false
                    }) { Text("امروز") }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDateSelected(selected) }) { Text("تأیید تاریخ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        },
    )
}
