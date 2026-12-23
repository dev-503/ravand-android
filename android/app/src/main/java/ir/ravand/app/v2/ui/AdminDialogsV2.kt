package ir.ravand.app.v2.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.ravand.app.v2.QrHelper
import ir.ravand.app.v2.RemoteEmployee
import ir.ravand.app.v2.RemoteEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmployeeFormDialog(
    initial: RemoteEmployee? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, family: String, username: String, phone: String, national: String, hourly: Int, leaveLimit: Int) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var family by remember { mutableStateOf(initial?.family ?: "") }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var national by remember { mutableStateOf(initial?.national ?: "") }
    var hourly by remember { mutableStateOf(initial?.hourly?.takeIf { it > 0 }?.toString() ?: "") }
    var leaveLimit by remember { mutableStateOf(initial?.leaveLimit?.toString() ?: "24") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "تعریف نیروی جدید" else "ویرایش اطلاعات نیرو", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = family, onValueChange = { family = it }, label = { Text("نام خانوادگی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("شناسه کاربری (انگلیسی)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("شماره همراه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = national, onValueChange = { national = it }, label = { Text("کد ملی") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hourly, onValueChange = { hourly = it }, label = { Text("دستمزد ساعتی (تومان)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = leaveLimit, onValueChange = { leaveLimit = it }, label = { Text("سقف مرخصی ماهانه (ساعت)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name.trim(), family.trim(), username.trim(),
                            phone.trim(), national.trim(),
                            hourly.toIntOrNull() ?: 0,
                            leaveLimit.toIntOrNull() ?: 24,
                        )
                    }
                },
                enabled = name.isNotBlank(),
            ) { Text(if (initial == null) "افزودن نیرو" else "ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}

@Composable
fun QrDisplayDialog(
    employeeName: String,
    qrPayload: String,
    paired: Boolean,
    deviceName: String,
    onRegenerate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val bmp = remember(qrPayload) { QrHelper.generateQrBitmap(qrPayload, 600) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("کد QR اتصال نیرو", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(employeeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "در اپ «رَوَند نیرو»، دکمه اسکن QR را بزنید و این تصویر را اسکن کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (bmp != null) {
                    Box(
                        modifier = Modifier
                            .size(230.dp)
                            .background(Color.White, RoundedCornerShape(14.dp))
                            .padding(10.dp),
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Text("خطا در ساخت QR", color = MaterialTheme.colorScheme.error)
                }
                if (paired) {
                    StatusPill("متصل به: ${deviceName.ifBlank { "موبایل نیرو" }}", Color(0xFFE8F7F1), Color(0xFF147D58))
                } else {
                    StatusPill("هنوز متصل نشده", Color(0xFFFFF4E5), Color(0xFFBD6E16))
                }
                TextButton(onClick = onRegenerate) {
                    Text("تولید کد جدید (قطع اتصال قبلی)")
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("بستن") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualAttendanceDialog(
    employees: List<RemoteEmployee>,
    preselectedEmployeeId: String? = null,
    initialKind: String = "check_in",
    onDismiss: () -> Unit,
    onSave: (employeeId: String, kind: String, occurredAt: String, note: String) -> Unit,
) {
    val nowStr = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()) }
    var selectedEmpId by remember { mutableStateOf(preselectedEmployeeId ?: employees.firstOrNull()?.id ?: "") }
    var empExpanded by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(initialKind) }
    var occurredAt by remember { mutableStateOf(nowStr) }
    var openDateTimePicker by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    if (openDateTimePicker) {
        PersianDateTimePickerDialog(
            initialIsoDateTime = occurredAt,
            title = "تاریخ و ساعت شمسی",
            onDismiss = { openDateTimePicker = false },
            onConfirmed = { iso, _ ->
                occurredAt = iso
                openDateTimePicker = false
            },
        )
    }

    val selectedEmpName = employees.firstOrNull { it.id == selectedEmpId }?.fullName ?: "انتخاب نیرو"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت دستی تردد / مرخصی / مأموریت", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = empExpanded, onExpandedChange = { empExpanded = it }) {
                    OutlinedTextField(
                        value = selectedEmpName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نیرو") },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = empExpanded, onDismissRequest = { empExpanded = false }) {
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text(emp.fullName) },
                                onClick = { selectedEmpId = emp.id; empExpanded = false },
                            )
                        }
                    }
                }

                Text("نوع ثبت", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("check_in" to "ورود", "check_out" to "خروج", "leave" to "مرخصی", "mission" to "مأموریت").forEach { (k, label) ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Text("تاریخ و ساعت (شمسی)", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(
                    onClick = { openDateTimePicker = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(RavandIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(JalaliCalendar.formatIsoDateTimeToPersian(occurredAt), fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیحات (اختیاری)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedEmpId.isNotBlank() && occurredAt.isNotBlank()) onSave(selectedEmpId, kind, occurredAt.trim(), note.trim()) },
                enabled = selectedEmpId.isNotBlank() && occurredAt.isNotBlank(),
            ) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}

@Composable
fun EditEventDialog(
    event: RemoteEvent,
    onDismiss: () -> Unit,
    onSave: (kind: String, occurredAt: String, note: String) -> Unit,
    onDelete: () -> Unit,
) {
    var kind by remember { mutableStateOf(event.kind) }
    var occurredAt by remember { mutableStateOf(event.occurredAt) }
    var openDateTimePicker by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(event.note) }

    if (openDateTimePicker) {
        PersianDateTimePickerDialog(
            initialIsoDateTime = occurredAt,
            title = "ویرایش تاریخ و ساعت شمسی",
            onDismiss = { openDateTimePicker = false },
            onConfirmed = { iso, _ ->
                occurredAt = iso
                openDateTimePicker = false
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ویرایش تایم و رویداد", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(event.employeeName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("check_in" to "ورود", "check_out" to "خروج", "leave" to "مرخصی", "mission" to "مأموریت").forEach { (k, label) ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Text("تاریخ و ساعت (شمسی)", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(
                    onClick = { openDateTimePicker = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(RavandIcons.Clock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(JalaliCalendar.formatIsoDateTimeToPersian(occurredAt), fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("یادداشت") },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("حذف این رویداد")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(kind, occurredAt.trim(), note.trim()) }) { Text("ذخیره تغییر") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
    )
}
