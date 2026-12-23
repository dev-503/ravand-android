package ir.ravand.app.v2.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.ravand.app.v2.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmployeeAppRoot(
    session: SessionStore,
    api: ApiClient,
) {
    val scope = rememberCoroutineScope()
    var paired by remember { mutableStateOf(session.isLoggedIn && session.role == "employee") }
    var scanningQr by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastErr by remember { mutableStateOf(false) }

    fun notify(msg: String, isError: Boolean = false) {
        toastErr = isError
        toast = msg
    }

    fun handleQrPayload(raw: String) {
        scanningQr = false
        scope.launch {
            try {
                val obj = JSONObject(raw)
                val apiUrl = obj.optString("api")
                val pairToken = obj.optString("token")
                if (apiUrl.isBlank() || pairToken.isBlank()) {
                    notify("کد QR متعلق به سامانه رَوَند نیست.", true)
                    return@launch
                }
                api.employeePair(apiUrl, pairToken)
                paired = true
                notify("اتصال با موفقیت انجام شد ✓")
            } catch (e: Exception) {
                notify(e.message ?: "کد QR نامعتبر است", true)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            scanningQr -> {
                QrScannerScreen(
                    onScanned = ::handleQrPayload,
                    onClose = { scanningQr = false },
                )
            }
            !paired -> {
                EmployeeOnboardingScreen(
                    onScanQr = { scanningQr = true },
                    onManualPair = ::handleQrPayload,
                )
            }
            else -> {
                EmployeeMainScreen(
                    session = session,
                    api = api,
                    notify = ::notify,
                    onUnpair = {
                        session.clearAuth()
                        paired = false
                    },
                )
            }
        }
        ToastBanner(toast, toastErr) { toast = null }
    }
}

@Composable
private fun EmployeeOnboardingScreen(
    onScanQr: () -> Unit,
    onManualPair: (String) -> Unit,
) {
    var showManual by remember { mutableStateOf(false) }
    var manualJson by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(RavandIcons.QrScan, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                }
                Text("رَوَند — نسخه نیرو", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "برای اتصال اولیه، کد QR اختصاصی خود را از اپ مدیر اسکن کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onScanQr,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(RavandIcons.Camera, null)
                    Spacer(Modifier.width(8.dp))
                    Text("اسکن کد QR مدیر", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { showManual = !showManual }) {
                    Text(if (showManual) "بستن ورود دستی" else "وارد کردن دستی کد اتصال")
                }
                if (showManual) {
                    OutlinedTextField(
                        value = manualJson,
                        onValueChange = { manualJson = it },
                        label = { Text("محتوای JSON کد QR") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onManualPair(manualJson.trim()) },
                        enabled = manualJson.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("اتصال") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmployeeMainScreen(
    session: SessionStore,
    api: ApiClient,
    notify: (String, Boolean) -> Unit,
    onUnpair: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<EmployeeDashboardData?>(null) }
    var wifiSnapshot by remember { mutableStateOf(WifiHelper.readCurrentWifi(context)) }
    var pendingFaceAction by remember { mutableStateOf<String?>(null) } // check_in | check_out
    var showLeaveDialog by remember { mutableStateOf(false) }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        wifiSnapshot = WifiHelper.readCurrentWifi(context)
        if (!granted) {
            notify("برای بررسی اتصال به وای‌فای شرکت، دسترسی Location الزامی است.", true)
        }
    }

    fun refresh() {
        wifiSnapshot = WifiHelper.readCurrentWifi(context)
        scope.launch {
            loading = true
            try {
                data = api.employeeDashboard()
            } catch (e: ApiException) {
                notify(e.message, true)
                if (e.code == 401) onUnpair()
            } catch (e: Exception) {
                notify(e.message ?: "خطا در ارتباط با سرور", true)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!WifiHelper.hasLocationPermission(context)) {
            locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        refresh()
    }

    val d = data
    val matchedNet = d?.let { WifiHelper.matchesAny(wifiSnapshot, it.allowedNetworks) }

    // صفحه تمام‌صفحه اسکن چهره برای ثبت ورود یا خروج
    val actionKind = pendingFaceAction
    if (actionKind != null && d != null) {
        FaceCaptureScreen(
            title = if (actionKind == "check_in") "ثبت ورود با چهره" else "ثبت خروج با چهره",
            subtitle = "صورت خود را مقابل دوربین جلو قرار دهید",
            startWithFrontCamera = true,
            onCaptured = { result ->
                pendingFaceAction = null
                val refDesc = FaceHelper.jsonToDescriptor(d.faceDescriptorJson)
                if (refDesc.isEmpty()) {
                    notify("الگوی چهره مرجع توسط مدیر تعریف نشده است.", true)
                    return@FaceCaptureScreen
                }
                val score = if (result.croppedFace != null && refDesc.size == result.descriptor.size) {
                    FaceHelper.matchBestScore(refDesc, result.croppedFace).first
                } else if (refDesc.size == result.descriptor.size) {
                    ((FaceHelper.similarity(refDesc, result.descriptor) + 0.25) / 1.25).coerceIn(0.0, 1.0)
                } else {
                    notify("الگوی چهره قبلی با نسخه جدید هماهنگ نیست؛ لطفاً مدیر چهره شما را مجدداً ثبت کند.", true)
                    return@FaceCaptureScreen
                }
                val threshold = d.faceMatchThreshold

                if (score < threshold) {
                    val pct = (score * 100).toInt()
                    notify("چهره مطابقت نداشت (شباهت: $pct٪). لطفاً مستقیم به دوربین نگاه کنید و دوباره بزنید.", true)
                    return@FaceCaptureScreen
                }

                scope.launch {
                    try {
                        val curWifi = WifiHelper.readCurrentWifi(context)
                        api.submitEmployeeAttendance(
                            kind = actionKind,
                            ssid = curWifi.ssid,
                            bssid = curWifi.bssid,
                            faceVerified = true,
                            faceScore = score,
                            selfieBase64 = result.imageBase64,
                        )
                        val label = if (actionKind == "check_in") "ورود" else "خروج"
                        notify("$label با موفقیت ثبت شد ✓ (تطابق چهره: ${(score * 100).toInt()}٪)", false)
                        refresh()
                    } catch (e: Exception) {
                        notify(e.message ?: "خطا در ثبت تردد", true)
                    }
                }
            },
            onClose = { pendingFaceAction = null },
        )
        return
    }

    fun startAttendanceFlow(kind: String) {
        val currentData = data ?: return
        if (!WifiHelper.hasLocationPermission(context)) {
            locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            notify("لطفاً ابتدا مجوز موقعیت مکانی را برای تشخیص وای‌فای شرکت تأیید کنید.", true)
            return
        }
        wifiSnapshot = WifiHelper.readCurrentWifi(context)
        if (!wifiSnapshot.isValid) {
            notify("به وای‌فای شرکت متصل نیستید یا GPS گوشی خاموش است.", true)
            return
        }
        val match = WifiHelper.matchesAny(wifiSnapshot, currentData.allowedNetworks)
        if (match == null) {
            val allowedNames = currentData.allowedNetworks.joinToString("، ") { it.ssid.ifBlank { it.bssid } }
            notify("این وای‌فای مجاز نیست. وای‌فای مجاز: $allowedNames", true)
            return
        }
        if (!currentData.hasFace) {
            notify("چهره شما هنوز توسط مدیر تعریف نشده است.", true)
            return
        }
        pendingFaceAction = kind
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(d?.fullName ?: session.employeeName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(d?.orgName ?: "رَوَند نیرو", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { refresh() }) { Icon(RavandIcons.Refresh, contentDescription = "به‌روزرسانی") }
                    IconButton(onClick = onUnpair) { Icon(RavandIcons.Logout, contentDescription = "قطع اتصال") }
                },
            )
        },
    ) { padding ->
        if (loading && d == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (d != null) {
            val (stBg, stFg) = statusBadgeColors(d.status)
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // کارت وضعیت وای‌فای شرکت
                item {
                    val okWifi = matchedNet != null
                    Card(
                        modifier = Modifier.a11yLiveStatus(
                            if (okWifi) "متصل به وای‌فای مجاز شرکت: ${matchedNet?.label}"
                            else "عدم اتصال به وای‌فای مجاز شرکت"
                        ),
                        shape = RoundedCornerShape(KashiA11y.CardCorner),
                        colors = CardDefaults.cardColors(
                            containerColor = if (okWifi) Color(0xFFE8F7F1) else Color(0xFFFFF4E5),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (okWifi) RavandIcons.Wifi else RavandIcons.WifiOff,
                                contentDescription = null,
                                tint = if (okWifi) Color(0xFF147D58) else Color(0xFFBD6E16),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (okWifi) "متصل به وای‌فای مجاز: ${matchedNet?.label}" else "عدم اتصال به وای‌فای شرکت",
                                    fontWeight = FontWeight.Bold,
                                    color = if (okWifi) Color(0xFF147D58) else Color(0xFF8A4B08),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    if (wifiSnapshot.ssid.isNotBlank()) "شبکه فعلی: ${wifiSnapshot.ssid} (${wifiSnapshot.bssid})"
                                    else if (!wifiSnapshot.hasPermission) "برای تشخیص وای‌فای، مجوز Location را فعال کنید"
                                    else "وای‌فای خاموش یا متصل نیست",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (okWifi) Color(0xFF1F6E52) else Color(0xFF9C6018),
                                )
                            }
                            if (!wifiSnapshot.hasPermission) {
                                TextButton(onClick = { locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                                    Text("اجازه")
                                }
                            }
                        }
                    }
                }

                // کارت اصلی ورود و خروج با چهره
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("وضعیت امروز شما", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(d.status, stBg, stFg)
                            }
                            if (!d.hasFace) {
                                Surface(color = Color(0xFFFDECEC), shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        "چهره شما هنوز توسط مدیر ثبت نشده است. برای فعال‌سازی به مدیر مراجعه کنید.",
                                        color = Color(0xFFC0392B),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp),
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Button(
                                onClick = { startAttendanceFlow(if (d.isOpen) "check_out" else "check_in") },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (d.isOpen) Color(0xFFC0392B) else MaterialTheme.colorScheme.primary,
                                ),
                            ) {
                                Icon(RavandIcons.Face, null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (d.isOpen) "ثبت خروج با اسکن چهره" else "ثبت ورود با اسکن چهره",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            OutlinedButton(
                                onClick = { showLeaveDialog = true },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(RavandIcons.Leave, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ثبت درخواست مرخصی")
                            }
                        }
                    }
                }

                // آمار ماهانه نیرو
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("ساعت امروز", fmtNum(d.todayHours, 1), "ساعت", Modifier.weight(1f))
                        StatTile("کارکرد ماه", fmtNum(d.workedHours, 1), "ساعت", Modifier.weight(1f))
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("مرخصی", fmtNum(d.leaveDays, 0), "روز", Modifier.weight(1f))
                        StatTile("مأموریت", fmtNum(d.missionDays, 0), "روز", Modifier.weight(1f))
                    }
                }

                // درخواست‌های مرخصی من
                if (d.leaveRequests.isNotEmpty()) {
                    item {
                        Text("درخواست‌های مرخصی من", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp).a11yHeading())
                    }
                    items(d.leaveRequests.take(5), key = { it.id }) { lr ->
                        val (bg, fg) = statusBadgeColors(lr.status)
                        val lbl = when (lr.status) {
                            "approved" -> "تأیید شده"
                            "rejected" -> "رد شده"
                            else -> "در انتظار تأیید"
                        }
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("مرخصی روز ${JalaliCalendar.formatIsoDateToPersian(lr.leaveDate)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    if (lr.reason.isNotBlank()) {
                                        Text(lr.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                StatusPill(lbl, bg, fg)
                            }
                        }
                    }
                }

                // آخرین ترددها
                item {
                    Text("آخرین ترددهای من", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp).a11yHeading())
                }
                items(d.events.take(15), key = { it.id }) { ev ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(JalaliCalendar.formatIsoDateTimeToPersian(ev.occurredAt), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (ev.note.isNotBlank()) {
                                    Text(ev.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusPill(kindLabel(ev.kind), kindColor(ev.kind).copy(alpha = 0.14f), kindColor(ev.kind))
                        }
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var leaveDate by remember { mutableStateOf(todayIso) }
        var reason by remember { mutableStateOf("") }
        var openDatePicker by remember { mutableStateOf(false) }

        if (openDatePicker) {
            PersianDatePickerDialog(
                initialIsoDate = leaveDate,
                title = "انتخاب تاریخ مرخصی (شمسی)",
                onDismiss = { openDatePicker = false },
                onDateSelected = { picked ->
                    leaveDate = picked.toGregorianIso()
                    openDatePicker = false
                },
            )
        }

        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("درخواست مرخصی", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("پس از تأیید مدیر، این روز به‌صورت خودکار مرخصی ثبت می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = { openDatePicker = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(RavandIcons.Calendar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(JalaliCalendar.formatIsoDateToPersian(leaveDate), fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("توضیح / علت") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        scope.launch {
                            runCatching { api.submitLeaveRequest(leaveDate.trim(), reason.trim()) }
                                .onSuccess { notify("درخواست مرخصی برای مدیر ارسال شد ✓", false); refresh() }
                                .onFailure { notify(it.message ?: "خطا در ارسال درخواست", true) }
                        }
                    },
                    enabled = leaveDate.matches(Regex("""\d{4}-\d{2}-\d{2}""")),
                ) { Text("ارسال درخواست") }
            },
            dismissButton = { TextButton(onClick = { showLeaveDialog = false }) { Text("انصراف") } },
        )
    }
}
