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
import java.util.Locale

/**
 * انتخابگر تاریخ و ساعت کامل هجری شمسی (Jalali Date + Hour/Minute Picker)
 * خروجی استاندارد میلادی YYYY-MM-DD HH:MM:00 برای ارسال به بک‌اند PHP
 */
@Composable
fun PersianDateTimePickerDialog(
    initialIsoDateTime: String,
    title: String = "انتخاب تاریخ و ساعت شمسی",
    onDismiss: () -> Unit,
    onConfirmed: (isoDateTime: String, displayPersian: String) -> Unit,
) {
    val today = remember { JalaliCalendar.today() }
    val initDate = remember(initialIsoDateTime) { JalaliCalendar.parseGregorianIso(initialIsoDateTime) ?: today }
    val initHour = remember(initialIsoDateTime) {
        if (initialIsoDateTime.length >= 13) initialIsoDateTime.substring(11, 13).toIntOrNull()?.coerceIn(0, 23) ?: 9 else 9
    }
    val initMinute = remember(initialIsoDateTime) {
        if (initialIsoDateTime.length >= 16) initialIsoDateTime.substring(14, 16).toIntOrNull()?.coerceIn(0, 59) ?: 0 else 0
    }

    var viewYear by remember { mutableIntStateOf(initDate.year) }
    var viewMonth by remember { mutableIntStateOf(initDate.month) }
    var selectedDate by remember { mutableStateOf(initDate) }
    var hour by remember { mutableIntStateOf(initHour) }
    var minute by remember { mutableIntStateOf(initMinute) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val daysCount = JalaliCalendar.daysInMonth(viewYear, viewMonth)
    val startWeekday = JalaliCalendar.weekdayOf(viewYear, viewMonth, 1)

    fun formattedPersianTime(): String =
        toPersianDigits("%02d:%02d".format(Locale.US, hour, minute))

    fun toIsoDateTime(): String =
        "${selectedDate.toGregorianIso()} %02d:%02d:00".format(Locale.US, hour, minute)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Icon(RavandIcons.Clock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // نوار سال و ماه شمسی
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (viewMonth == 1) { viewMonth = 12; viewYear-- } else viewMonth--
                    }) { Icon(RavandIcons.ChevronRight, contentDescription = "ماه قبل") }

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
                    }) { Icon(RavandIcons.ChevronLeft, contentDescription = "ماه بعد") }
                }

                if (showMonthPicker) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0 until 4) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (c in 0 until 3) {
                                    val m = r * 3 + c + 1
                                    val isCur = m == viewMonth
                                    Surface(
                                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { viewMonth = m; showMonthPicker = false },
                                        color = if (isCur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            JalaliCalendar.monthName(m),
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            textAlign = TextAlign.Center,
                                            color = if (isCur) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        JalaliCalendar.WEEKDAYS_SHORT.forEach { d ->
                            Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                    }
                    val totalCells = startWeekday + daysCount
                    val rows = (totalCells + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (r in 0 until rows) {
                            Row(Modifier.fillMaxWidth()) {
                                for (c in 0 until 7) {
                                    val day = (r * 7 + c) - startWeekday + 1
                                    if (day in 1..daysCount) {
                                        val isSel = selectedDate.year == viewYear && selectedDate.month == viewMonth && selectedDate.day == day
                                        val isToday = today.year == viewYear && today.month == viewMonth && today.day == day
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp)
                                                .padding(1.dp)
                                                .clip(CircleShape)
                                                .background(if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .then(if (isToday && !isSel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                                .clickable { selectedDate = JalaliDate(viewYear, viewMonth, day) },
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

                HorizontalDivider()

                // انتخاب ساعت و دقیقه
                Text("ساعت و دقیقه", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // ساعت
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("ساعت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(onClick = { hour = (hour + 23) % 24 }, modifier = Modifier.size(36.dp)) { Text("−", fontWeight = FontWeight.Bold) }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(toPersianDigits("%02d".format(Locale.US, hour)), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalIconButton(onClick = { hour = (hour + 1) % 24 }, modifier = Modifier.size(36.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                        }
                    }

                    Text(":", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))

                    // دقیقه
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("دقیقه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(onClick = { minute = (minute + 55) % 60 }, modifier = Modifier.size(36.dp)) { Text("−", fontWeight = FontWeight.Bold) }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                                Text(toPersianDigits("%02d".format(Locale.US, minute)), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            FilledTonalIconButton(onClick = { minute = (minute + 5) % 60 }, modifier = Modifier.size(36.dp)) { Text("+", fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                // خلاصه تاریخ و ساعت انتخاب‌شده
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedDate.toPersianFull()} · ${formattedPersianTime()}", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        TextButton(
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            onClick = {
                                viewYear = today.year
                                viewMonth = today.month
                                selectedDate = today
                                showMonthPicker = false
                            },
                        ) { Text("امروز", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirmed(toIsoDateTime(), "${selectedDate.toPersianFull()} · ${formattedPersianTime()}")
            }) { Text("تأیید زمان") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        },
    )
}

/**
 * انتخابگر بازه تاریخ شمسی (مطابق Kashi Persian Date Range Picker)
 * برای گزارش‌گیری و محاسبه حقوق در بازه‌های دلخواه
 */
@Composable
fun PersianDateRangePickerDialog(
    initialStartIso: String,
    initialEndIso: String,
    onDismiss: () -> Unit,
    onRangeSelected: (startIso: String, endIso: String) -> Unit,
) {
    val today = remember { JalaliCalendar.today() }
    val initS = remember { JalaliCalendar.parseGregorianIso(initialStartIso) ?: JalaliDate(today.year, today.month, 1) }
    val initE = remember { JalaliCalendar.parseGregorianIso(initialEndIso) ?: today }

    var viewYear by remember { mutableIntStateOf(initS.year) }
    var viewMonth by remember { mutableIntStateOf(initS.month) }
    var startDate by remember { mutableStateOf<JalaliDate?>(initS) }
    var endDate by remember { mutableStateOf<JalaliDate?>(initE) }

    fun toKey(d: JalaliDate): Int = d.year * 10000 + d.month * 100 + d.day

    val daysCount = JalaliCalendar.daysInMonth(viewYear, viewMonth)
    val startWeekday = JalaliCalendar.weekdayOf(viewYear, viewMonth, 1)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتخاب بازه تاریخ شمسی", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (viewMonth == 1) { viewMonth = 12; viewYear-- } else viewMonth-- }) { Icon(RavandIcons.ChevronRight, null) }
                    Text("${JalaliCalendar.monthName(viewMonth)} ${toPersianDigits(viewYear.toString())}", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (viewMonth == 12) { viewMonth = 1; viewYear++ } else viewMonth++ }) { Icon(RavandIcons.ChevronLeft, null) }
                }
                Row(Modifier.fillMaxWidth()) {
                    JalaliCalendar.WEEKDAYS_SHORT.forEach { d ->
                        Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    }
                }
                val rows = ((startWeekday + daysCount) + 6) / 7
                val sKey = startDate?.let(::toKey)
                val eKey = endDate?.let(::toKey)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val day = (r * 7 + c) - startWeekday + 1
                                if (day in 1..daysCount) {
                                    val cur = JalaliDate(viewYear, viewMonth, day)
                                    val cKey = toKey(cur)
                                    val isEdge = cKey == sKey || cKey == eKey
                                    val inRange = sKey != null && eKey != null && cKey > sKey && cKey < eKey
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .background(if (inRange) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                            .clip(CircleShape)
                                            .background(if (isEdge) MaterialTheme.colorScheme.primary else Color.Transparent)
                                            .clickable {
                                                if (startDate == null || endDate != null) {
                                                    startDate = cur
                                                    endDate = null
                                                } else if (toKey(cur) < toKey(startDate!!)) {
                                                    endDate = startDate
                                                    startDate = cur
                                                } else {
                                                    endDate = cur
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            toPersianDigits(day.toString()),
                                            color = when {
                                                isEdge -> MaterialTheme.colorScheme.onPrimary
                                                inRange -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isEdge) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                Text(
                    "از: ${startDate?.toPersianFull() ?: "—"}  تا: ${endDate?.toPersianFull() ?: "انتخاب کنید"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = startDate != null && endDate != null,
                onClick = { onRangeSelected(startDate!!.toGregorianIso(), endDate!!.toGregorianIso()) },
            ) { Text("اعمال بازه") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
