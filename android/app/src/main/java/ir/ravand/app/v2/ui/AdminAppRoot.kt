package ir.ravand.app.v2.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ir.ravand.app.v2.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AdminAppRoot(
    session: SessionStore,
    api: ApiClient,
    onThemeChanged: (theme: String, font: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loggedIn by remember { mutableStateOf(session.isLoggedIn && session.role == "admin") }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastErr by remember { mutableStateOf(false) }

    fun notify(msg: String, isError: Boolean = false) {
        toastErr = isError
        toast = msg
    }

    Box(Modifier.fillMaxSize()) {
        if (!loggedIn) {
            AdminLoginScreenV2(
                initialUrl = session.apiUrl,
                onLogin = { url, user, pass, onDone ->
                    scope.launch {
                        try {
                            api.adminLogin(url, user, pass)
                            loggedIn = true
                            notify("خوش آمدید")
                        } catch (e: Exception) {
                            notify(e.message ?: "خطا در ورود", true)
                        } finally {
                            onDone()
                        }
                    }
                },
            )
        } else {
            AdminMainScaffold(
                session = session,
                api = api,
                notify = ::notify,
                onThemeChanged = onThemeChanged,
                onLogout = {
                    session.clearAuth()
                    loggedIn = false
                },
            )
        }
        ToastBanner(toast, toastErr) { toast = null }
    }
}

@Composable
private fun AdminLoginScreenV2(
    initialUrl: String,
    onLogin: (url: String, user: String, pass: String, onDone: () -> Unit) -> Unit,
) {
    var apiUrl by remember { mutableStateOf(initialUrl.ifBlank { "https://example.com/ravand/api.php" }) }
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("admin") }
    var loading by remember { mutableStateOf(false) }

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
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("ر", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Text("رَوَند — پنل مدیر", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "آدرس بک‌اند PHP هاست و اطلاعات ورود مدیر را وارد کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    label = { Text("آدرس API سرور PHP") },
                    placeholder = { Text("https://domain.com/ravand/api.php") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("نام کاربری مدیر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("رمز عبور") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        loading = true
                        onLogin(apiUrl, username, password) { loading = false }
                    },
                    enabled = !loading && apiUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    else Text("ورود به پنل مدیریت", fontWeight = FontWeight.Bold)
                }
                Text(
                    "پیش‌فرض اولیه: admin / admin",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminMainScaffold(
    session: SessionStore,
    api: ApiClient,
    notify: (String, Boolean) -> Unit,
    onThemeChanged: (String, String) -> Unit,
    onLogout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var dashboard by remember { mutableStateOf<AdminDashboardData?>(null) }
    var networks by remember { mutableStateOf<List<RemoteNetwork>>(emptyList()) }
    var leaveRequests by remember { mutableStateOf<List<RemoteLeaveRequest>>(emptyList()) }
    var periods by remember { mutableStateOf<List<RemotePeriod>>(emptyList()) }
    var payroll by remember { mutableStateOf<PayrollReport?>(null) }
    var allEvents by remember { mutableStateOf<List<RemoteEvent>>(emptyList()) }

    // دیالوگ‌ها و دوربین
    var showAddEmp by remember { mutableStateOf(false) }
    var editingEmp by remember { mutableStateOf<RemoteEmployee?>(null) }
    var qrEmp by remember { mutableStateOf<RemoteEmployee?>(null) }
    var faceEnrollEmp by remember { mutableStateOf<RemoteEmployee?>(null) }
    var manualAttForEmp by remember { mutableStateOf<String?>(null) }
    var showManualAtt by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<RemoteEvent?>(null) }

    fun reloadAll() {
        scope.launch {
            loading = true
            try {
                val dash = api.adminDashboard()
                dashboard = dash
                onThemeChanged(dash.settings.theme, dash.settings.font)
                networks = api.listNetworks()
                leaveRequests = api.listAdminLeaveRequests()
                periods = api.listPeriods()
                allEvents = api.listEvents()
                val curPeriod = periods.firstOrNull()
                if (curPeriod != null) {
                    payroll = api.getPayroll(curPeriod.startsOn, curPeriod.endsOn)
                } else {
                    val cal = Calendar.getInstance()
                    val start = SimpleDateFormat("yyyy-MM-01", Locale.US).format(cal.time)
                    val end = SimpleDateFormat("yyyy-MM-", Locale.US).format(cal.time) +
                        cal.getActualMaximum(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
                    payroll = api.getPayroll(start, end)
                }
            } catch (e: ApiException) {
                notify(e.message, true)
                if (e.code == 401) onLogout()
            } catch (e: Exception) {
                notify(e.message ?: "خطا در بارگذاری اطلاعات", true)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { reloadAll() }

    // حالت تمام‌صفحه ثبت چهره نیرو توسط مدیر
    val enrollTarget = faceEnrollEmp
    if (enrollTarget != null) {
        FaceCaptureScreen(
            title = "ثبت چهره ${enrollTarget.fullName}",
            subtitle = "صورت نیرو را مستقیم مقابل دوربین نگه دارید",
            startWithFrontCamera = false,
            onCaptured = { result ->
                faceEnrollEmp = null
                scope.launch {
                    try {
                        api.uploadEmployeeFace(enrollTarget.id, result.imageBase64, result.descriptorJson)
                        notify("چهره ${enrollTarget.fullName} با موفقیت ذخیره شد ✓", false)
                        reloadAll()
                    } catch (e: Exception) {
                        notify(e.message ?: "خطا در ذخیره چهره", true)
                    }
                }
            },
            onClose = { faceEnrollEmp = null },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(dashboard?.settings?.orgName ?: session.orgName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("پنل مدیریت رَوَند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { reloadAll() }) {
                        Icon(RavandIcons.Refresh, contentDescription = "به‌روزرسانی")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(if (tab == 0) RavandIcons.DashboardBold else RavandIcons.Dashboard, null) }, label = { Text("پیشخوان") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(if (tab == 1) RavandIcons.EmployeesBold else RavandIcons.Employees, null) }, label = { Text("پرسنل") })
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = {
                        BadgedBox(badge = {
                            val cnt = dashboard?.stats?.pendingLeaves ?: 0
                            if (cnt > 0) Badge { Text(toPersianDigits(cnt.toString())) }
                        }) { Icon(if (tab == 2) RavandIcons.RequestsBold else RavandIcons.Requests, null) }
                    },
                    label = { Text("درخواست") },
                )
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(RavandIcons.Monthly, null) }, label = { Text("ماهانه") })
                NavigationBarItem(selected = tab == 4, onClick = { tab = 4 }, icon = { Icon(RavandIcons.Settings, null) }, label = { Text("تنظیمات") })
            }
        },
        floatingActionButton = {
            if (tab == 1) {
                FloatingActionButton(onClick = { showAddEmp = true }) {
                    Icon(RavandIcons.AddPerson, contentDescription = "تعریف نیرو")
                }
            } else if (tab == 0 || tab == 2) {
                FloatingActionButton(onClick = { manualAttForEmp = null; showManualAtt = true }) {
                    Icon(RavandIcons.Add, contentDescription = "ثبت دستی")
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (loading && dashboard == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                when (tab) {
                    0 -> AdminDashboardTab(
                        data = dashboard,
                        events = allEvents,
                        onEditEvent = { editingEvent = it },
                        onOpenNetworks = { tab = 4 },
                        onOpenLeaves = { tab = 2 },
                    )
                    1 -> AdminEmployeesTab(
                        employees = dashboard?.employees ?: emptyList(),
                        onAdd = { showAddEmp = true },
                        onEdit = { editingEmp = it },
                        onQr = { qrEmp = it },
                        onFace = { faceEnrollEmp = it },
                        onManualAtt = { manualAttForEmp = it.id; showManualAtt = true },
                        onDelete = { emp ->
                            scope.launch {
                                runCatching { api.deleteEmployee(emp.id) }
                                    .onSuccess { notify("نیرو حذف شد", false); reloadAll() }
                                    .onFailure { notify(it.message ?: "خطا در حذف", true) }
                            }
                        },
                    )
                    2 -> AdminLeavesTab(
                        leaves = leaveRequests,
                        onDecide = { lr, approved ->
                            scope.launch {
                                runCatching { api.decideLeaveRequest(lr.id, approved, "") }
                                    .onSuccess {
                                        notify(if (approved) "مرخصی تأیید و خودکار ثبت شد ✓" else "درخواست رد شد", false)
                                        reloadAll()
                                    }
                                    .onFailure { notify(it.message ?: "خطا", true) }
                            }
                        },
                        onRegisterManual = { manualAttForEmp = null; showManualAtt = true },
                    )
                    3 -> AdminPayrollTab(
                        periods = periods,
                        payroll = payroll,
                        onLoadRange = { s, e ->
                            scope.launch {
                                runCatching { api.getPayroll(s, e) }
                                    .onSuccess { payroll = it }
                                    .onFailure { notify(it.message ?: "خطا", true) }
                            }
                        },
                        onAddPeriod = { title, s, e ->
                            scope.launch {
                                runCatching { api.addPeriod(title, s, e) }
                                    .onSuccess { notify("دوره اضافه شد", false); reloadAll() }
                                    .onFailure { notify(it.message ?: "خطا", true) }
                            }
                        },
                    )
                    4 -> AdminSettingsTab(
                        session = session,
                        settings = dashboard?.settings ?: RemoteSettings(),
                        networks = networks,
                        onAddNetwork = { label, ssid, bssid ->
                            scope.launch {
                                runCatching { api.addNetwork(label, ssid, bssid) }
                                    .onSuccess { notify("وای‌فای شرکت ثبت شد ✓", false); reloadAll() }
                                    .onFailure { notify(it.message ?: "خطا", true) }
                            }
                        },
                        onDeleteNetwork = { id ->
                            scope.launch {
                                runCatching { api.deleteNetwork(id) }
                                    .onSuccess { notify("شبکه حذف شد", false); reloadAll() }
                                    .onFailure { notify(it.message ?: "خطا", true) }
                            }
                        },
                        onSaveSettings = { org, workH, theme, font, adminUser, curP, newP, threshold ->
                            scope.launch {
                                runCatching { api.updateSettings(org, workH, theme, font, adminUser, curP, newP, threshold) }
                                    .onSuccess {
                                        onThemeChanged(theme, font)
                                        notify("تنظیمات ذخیره شد ✓", false)
                                        reloadAll()
                                    }
                                    .onFailure { notify(it.message ?: "خطا در ذخیره", true) }
                            }
                        },
                        onLogout = onLogout,
                        notify = notify,
                    )
                }
            }
        }
    }

    if (showAddEmp) {
        EmployeeFormDialog(
            onDismiss = { showAddEmp = false },
            onSave = { n, f, u, p, nat, h, l ->
                showAddEmp = false
                scope.launch {
                    runCatching { api.createEmployee(n, f, u, p, nat, h, l) }
                        .onSuccess {
                            notify("نیروی جدید تعریف شد ✓", false)
                            reloadAll()
                        }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
        )
    }

    editingEmp?.let { emp ->
        EmployeeFormDialog(
            initial = emp,
            onDismiss = { editingEmp = null },
            onSave = { n, f, u, p, nat, h, l ->
                editingEmp = null
                scope.launch {
                    runCatching { api.updateEmployee(emp.id, n, f, u, p, nat, h, l) }
                        .onSuccess { notify("اطلاعات ویرایش شد ✓", false); reloadAll() }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
        )
    }

    qrEmp?.let { emp ->
        QrDisplayDialog(
            employeeName = emp.fullName,
            qrPayload = emp.qrPayload,
            paired = emp.paired,
            deviceName = emp.deviceName,
            onRegenerate = {
                scope.launch {
                    runCatching { api.regenerateQr(emp.id) }
                        .onSuccess { newPayload ->
                            qrEmp = emp.copy(qrPayload = newPayload, paired = false, deviceName = "")
                            notify("کد QR جدید تولید شد", false)
                            reloadAll()
                        }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
            onDismiss = { qrEmp = null },
        )
    }

    if (showManualAtt) {
        ManualAttendanceDialog(
            employees = dashboard?.employees ?: emptyList(),
            preselectedEmployeeId = manualAttForEmp,
            onDismiss = { showManualAtt = false },
            onSave = { empId, kind, at, note ->
                showManualAtt = false
                scope.launch {
                    runCatching { api.addManualAttendance(empId, kind, at, note) }
                        .onSuccess { notify("رویداد با موفقیت ثبت شد ✓", false); reloadAll() }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
        )
    }

    editingEvent?.let { ev ->
        EditEventDialog(
            event = ev,
            onDismiss = { editingEvent = null },
            onSave = { kind, at, note ->
                editingEvent = null
                scope.launch {
                    runCatching { api.editEvent(ev.id, kind, at, note) }
                        .onSuccess { notify("تایم ویرایش شد ✓", false); reloadAll() }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
            onDelete = {
                editingEvent = null
                scope.launch {
                    runCatching { api.deleteEvent(ev.id) }
                        .onSuccess { notify("رویداد حذف شد", false); reloadAll() }
                        .onFailure { notify(it.message ?: "خطا", true) }
                }
            },
        )
    }
}

@Composable
private fun AdminDashboardTab(
    data: AdminDashboardData?,
    events: List<RemoteEvent>,
    onEditEvent: (RemoteEvent) -> Unit,
    onOpenNetworks: () -> Unit,
    onOpenLeaves: () -> Unit,
) {
    val stats = data?.stats ?: RemoteStats()
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("کل نیروها", fmtNum(stats.total, 0), "نفر", Modifier.weight(1f))
                StatTile("حاضر فعلی", fmtNum(stats.present, 0), "نفر", Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("کارکرد این ماه", fmtNum(stats.workedHours, 1), "ساعت", Modifier.weight(1f))
                StatTile("اضافه‌کاری", fmtNum(stats.overtime, 1), "ساعت", Modifier.weight(1f))
            }
        }
        if (stats.networksCount == 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenNetworks() },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4E5)),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RavandIcons.WifiOff, contentDescription = null, tint = Color(0xFFBD6E16))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "هنوز وای‌فای شرکت تعریف نشده است. برای ثبت بزنید.",
                            color = Color(0xFF7A440A),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        if (stats.pendingLeaves > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenLeaves() },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFECF1FF)),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RavandIcons.Notification, contentDescription = null, tint = Color(0xFF3B61C7))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${fmtNum(stats.pendingLeaves, 0)} درخواست مرخصی در انتظار تأیید دارید.",
                            color = Color(0xFF223E88),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        item {
            Text(
                "آخرین ترددها (برای ویرایش تایم بزنید)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp).a11yHeading(),
            )
        }
        items(events.take(25), key = { it.id }) { ev ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onEditEvent(ev) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ev.employeeName.ifBlank { ev.employeeId }, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(JalaliCalendar.formatIsoDateTimeToPersian(ev.occurredAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ev.wifiSsid.isNotBlank() || ev.note.isNotBlank()) {
                            Text(
                                listOfNotNull(
                                    ev.wifiSsid.takeIf { it.isNotBlank() }?.let { "وای‌فای: $it" },
                                    if (ev.faceVerified) "چهره ✓" else null,
                                    ev.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StatusPill(kindLabel(ev.kind), kindColor(ev.kind).copy(alpha = 0.14f), kindColor(ev.kind))
                    Spacer(Modifier.width(6.dp))
                    Icon(RavandIcons.Edit, contentDescription = "ویرایش تایم", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun AdminEmployeesTab(
    employees: List<RemoteEmployee>,
    onAdd: () -> Unit,
    onEdit: (RemoteEmployee) -> Unit,
    onQr: (RemoteEmployee) -> Unit,
    onFace: (RemoteEmployee) -> Unit,
    onManualAtt: (RemoteEmployee) -> Unit,
    onDelete: (RemoteEmployee) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var deleteConfirm by remember { mutableStateOf<RemoteEmployee?>(null) }
    val filtered = employees.filter {
        query.isBlank() || it.fullName.contains(query, true) || it.username.contains(query, true)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("جستجوی نیرو...") },
                leadingIcon = { Icon(RavandIcons.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
        }
        if (filtered.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("هنوز نیرویی ثبت نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onAdd) { Text("تعریف اولین نیرو") }
                }
            }
        }
        items(filtered, key = { it.id }) { emp ->
            val (bg, fg) = statusBadgeColors(emp.status)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarCircle(emp.initials, emp.color, 44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(emp.fullName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("${emp.username} · کارکرد ماه: ${fmtNum(emp.hours, 1)} س", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(emp.status, bg, fg)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            if (emp.paired) "اپ متصل ✓" else "بدون اتصال QR",
                            if (emp.paired) Color(0xFFE8F7F1) else Color(0xFFF1F4F3),
                            if (emp.paired) Color(0xFF147D58) else Color(0xFF6B7B77),
                        )
                        StatusPill(
                            if (emp.hasFace) "چهره ثبت شده ✓" else "چهره ثبت نشده",
                            if (emp.hasFace) Color(0xFFECF1FF) else Color(0xFFFFF4E5),
                            if (emp.hasFace) Color(0xFF3B61C7) else Color(0xFFBD6E16),
                        )
                    }
                    // نمایش آخرین تایم ورود و خروج به شمسی
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(RavandIcons.Clock, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF147D58))
                                Text(
                                    "ورود: ${if (emp.lastCheckIn.isNotBlank()) JalaliCalendar.formatIsoDateTimeToPersian(emp.lastCheckIn) else "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "خروج: ${if (emp.lastCheckOut.isNotBlank()) JalaliCalendar.formatIsoDateTimeToPersian(emp.lastCheckOut) else "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedButton(onClick = { onQr(emp) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) {
                            Icon(RavandIcons.QrCode, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("QR", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { onFace(emp) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) {
                            Icon(RavandIcons.Face, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("چهره", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { onManualAtt(emp) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) {
                            Icon(RavandIcons.Clock, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ثبت", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onEdit(emp) }) {
                            Icon(RavandIcons.Edit, contentDescription = "ویرایش")
                        }
                        IconButton(onClick = { deleteConfirm = emp }) {
                            Icon(RavandIcons.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    deleteConfirm?.let { emp ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("حذف نیرو") },
            text = { Text("آیا از حذف «${emp.fullName}» و تمام سوابق او مطمئن هستید؟") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { deleteConfirm = null; onDelete(emp) },
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text("انصراف") } },
        )
    }
}

@Composable
private fun AdminLeavesTab(
    leaves: List<RemoteLeaveRequest>,
    onDecide: (RemoteLeaveRequest, Boolean) -> Unit,
    onRegisterManual: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("درخواست‌های مرخصی نیروها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.a11yHeading())
                TextButton(onClick = onRegisterManual) { Text("+ ثبت مأموریت / مرخصی") }
            }
        }
        if (leaves.isEmpty()) {
            item {
                Text("درخواستی ثبت نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            }
        }
        items(leaves, key = { it.id }) { lr ->
            val (bg, fg) = statusBadgeColors(lr.status)
            val label = when (lr.status) {
                "approved" -> "تأیید شده"
                "rejected" -> "رد شده"
                else -> "در انتظار"
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(lr.employeeName.ifBlank { lr.username }, fontWeight = FontWeight.Bold)
                        StatusPill(label, bg, fg)
                    }
                    Text("تاریخ درخواست: ${JalaliCalendar.formatIsoDateToPersian(lr.leaveDate)}", style = MaterialTheme.typography.bodySmall)
                    if (lr.reason.isNotBlank()) {
                        Text("علت: ${lr.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (lr.status == "pending") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onDecide(lr, true) }, modifier = Modifier.weight(1f)) {
                                Text("تأیید و ثبت مرخصی")
                            }
                            OutlinedButton(
                                onClick = { onDecide(lr, false) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) { Text("رد درخواست") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPayrollTab(
    periods: List<RemotePeriod>,
    payroll: PayrollReport?,
    onLoadRange: (String, String) -> Unit,
    onAddPeriod: (String, String, String) -> Unit,
) {
    val todayJ = remember { JalaliCalendar.today() }
    var selectedYear by remember { mutableIntStateOf(todayJ.year) }
    var selectedMonth by remember { mutableIntStateOf(todayJ.month) }
    var showAdd by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }

    if (showRangePicker) {
        val (defS, defE) = JalaliCalendar.monthRangeGregorian(selectedYear, selectedMonth)
        PersianDateRangePickerDialog(
            initialStartIso = payroll?.startsOn ?: defS,
            initialEndIso = payroll?.endsOn ?: defE,
            onDismiss = { showRangePicker = false },
            onRangeSelected = { s, e ->
                showRangePicker = false
                onLoadRange(s, e)
            },
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("محاسبه تایم دوره ماهانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.a11yHeading())
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showRangePicker = true }) { Text("بازه دلخواه") }
                    TextButton(onClick = { showAdd = true }) { Text("+ دوره") }
                }
            }
        }
        // انتخاب سال شمسی و ۱۲ ماه کامل
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedYear-- }) { Icon(RavandIcons.ChevronRight, contentDescription = "سال قبل") }
                        Text("سال ${toPersianDigits(selectedYear.toString())}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { selectedYear++ }) { Icon(RavandIcons.ChevronLeft, contentDescription = "سال بعد") }
                    }
                    for (r in 0 until 3) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (c in 0 until 4) {
                                val m = r * 4 + c + 1
                                val isSel = m == selectedMonth
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedMonth = m
                                        val (s, e) = JalaliCalendar.monthRangeGregorian(selectedYear, m)
                                        onLoadRange(s, e)
                                    },
                                    label = { Text(JalaliCalendar.monthName(m), style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (payroll != null) {
            item {
                Text(
                    "بازه شمسی: ${JalaliCalendar.formatIsoDateToPersian(payroll.startsOn)} تا ${JalaliCalendar.formatIsoDateToPersian(payroll.endsOn)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(payroll.rows, key = { it.employeeId }) { row ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(row.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("کارکرد: ${fmtNum(row.workedHours, 1)} س", style = MaterialTheme.typography.bodySmall)
                            Text("اضافه‌کاری: ${fmtNum(row.overtimeHours, 1)} س", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("مرخصی: ${fmtNum(row.leaveDays, 0)} روز", style = MaterialTheme.typography.bodySmall)
                            Text("مأموریت: ${fmtNum(row.missionDays, 0)} روز", style = MaterialTheme.typography.bodySmall)
                        }
                        if (row.hourlyRate > 0) {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Text(
                                "مبلغ برآوردی: ${fmtNum(row.estimatedPay, 0)} تومان",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        val (defS, defE) = remember { JalaliCalendar.monthRangeGregorian(todayJ.year, todayJ.month) }
        var title by remember { mutableStateOf("${JalaliCalendar.monthName(todayJ.month)} ${toPersianDigits(todayJ.year.toString())}") }
        var starts by remember { mutableStateOf(defS) }
        var ends by remember { mutableStateOf(defE) }
        var pickStart by remember { mutableStateOf(false) }
        var pickEnd by remember { mutableStateOf(false) }

        if (pickStart) {
            PersianDatePickerDialog(starts, "شروع دوره (شمسی)", { pickStart = false }) { starts = it.toGregorianIso(); pickStart = false }
        }
        if (pickEnd) {
            PersianDatePickerDialog(ends, "پایان دوره (شمسی)", { pickEnd = false }) { ends = it.toGregorianIso(); pickEnd = false }
        }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("تعریف دوره ماهانه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان دوره") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(RavandIcons.Calendar, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("از: ${JalaliCalendar.formatIsoDateToPersian(starts)}")
                    }
                    OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(RavandIcons.Calendar, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تا: ${JalaliCalendar.formatIsoDateToPersian(ends)}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAdd = false; onAddPeriod(title.trim(), starts.trim(), ends.trim()) }, enabled = title.isNotBlank()) { Text("ثبت") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("انصراف") } },
        )
    }
}

@Composable
private fun AdminSettingsTab(
    session: SessionStore,
    settings: RemoteSettings,
    networks: List<RemoteNetwork>,
    onAddNetwork: (label: String, ssid: String, bssid: String) -> Unit,
    onDeleteNetwork: (String) -> Unit,
    onSaveSettings: (org: String, workH: Double, theme: String, font: String, adminUser: String, curPass: String, newPass: String, threshold: Double) -> Unit,
    onLogout: () -> Unit,
    notify: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var netLabel by remember { mutableStateOf("وای‌فای شرکت") }
    var netSsid by remember { mutableStateOf("") }
    var netBssid by remember { mutableStateOf("") }

    var orgName by remember(settings.orgName) { mutableStateOf(settings.orgName) }
    var workHours by remember(settings.workHoursPerDay) { mutableStateOf(settings.workHoursPerDay.toString()) }
    var threshold by remember(settings.faceMatchThreshold) { mutableStateOf(settings.faceMatchThreshold.toString()) }
    var adminUser by remember(settings.adminUsername) { mutableStateOf(settings.adminUsername) }
    var curPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var selectedTheme by remember(settings.theme) { mutableStateOf(settings.theme) }
    var selectedFont by remember(settings.font) { mutableStateOf(settings.font) }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val info = WifiHelper.readCurrentWifi(context)
            if (info.ssid.isNotBlank()) netSsid = info.ssid
            if (info.bssid.isNotBlank()) netBssid = info.bssid
            if (info.isValid) notify("وای‌فای فعلی تشخیص داده شد ✓", false)
            else notify("به وای‌فای متصل نیستید یا GPS خاموش است", true)
        } else {
            notify("برای خواندن نام و مک‌آدرس وای‌فای مجوز Location لازم است", true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // بخش وای‌فای لوکال شرکت
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تعریف اینترنت لوکال شرکت (وای‌فای مجاز)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text("نیروها فقط زمانی می‌توانند ورود و خروج بزنند که به یکی از این شبکه‌ها متصل باشند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedButton(
                        onClick = {
                            if (WifiHelper.hasLocationPermission(context)) {
                                val info = WifiHelper.readCurrentWifi(context)
                                if (info.ssid.isNotBlank()) netSsid = info.ssid
                                if (info.bssid.isNotBlank()) netBssid = info.bssid
                                if (info.isValid) notify("وای‌فای فعلی خوانده شد ✓", false)
                                else notify("لطفاً به وای‌فای شرکت وصل شوید و Location را روشن کنید", true)
                            } else {
                                locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(RavandIcons.WifiDetect, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تشخیص خودکار وای‌فای فعلی")
                    }

                    OutlinedTextField(value = netLabel, onValueChange = { netLabel = it }, label = { Text("نام برچسب (مثلاً دفتر مرکزی)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = netSsid, onValueChange = { netSsid = it }, label = { Text("نام وای‌فای (SSID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = netBssid, onValueChange = { netBssid = it }, label = { Text("مک‌آدرس مودم (BSSID)") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            onAddNetwork(netLabel.trim(), netSsid.trim(), netBssid.trim())
                            netSsid = ""
                            netBssid = ""
                        },
                        enabled = netSsid.isNotBlank() || netBssid.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("افزودن وای‌فای مجاز") }

                    networks.forEach { n ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(n.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        listOfNotNull(n.ssid.takeIf { it.isNotBlank() }, n.bssid.takeIf { it.isNotBlank() }).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDeleteNetwork(n.id) }) {
                                    Icon(RavandIcons.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // تنظیمات سازمان و امنیت
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تنظیمات سازمان", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = orgName, onValueChange = { orgName = it }, label = { Text("نام مجموعه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = workHours, onValueChange = { workHours = it }, label = { Text("ساعت کاری روزانه (پیش‌فرض ۸)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("دقت تطابق چهره (0.5 تا 0.9)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = adminUser, onValueChange = { adminUser = it }, label = { Text("نام کاربری مدیر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = curPass, onValueChange = { curPass = it }, label = { Text("رمز فعلی (فقط برای تغییر رمز)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPass, onValueChange = { newPass = it }, label = { Text("رمز جدید (اختیاری)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text("تم رنگی", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("mint" to "سبز", "blue" to "آبی", "dark" to "نارنجی", "brown" to "قهوه‌ای", "mono" to "خاکستری").forEach { (id, lbl) ->
                            FilterChip(selected = selectedTheme == id, onClick = { selectedTheme = id }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
                        }
                    }

                    Button(
                        onClick = {
                            onSaveSettings(
                                orgName.trim(),
                                workHours.toDoubleOrNull() ?: 8.0,
                                selectedTheme,
                                selectedFont,
                                adminUser.trim(),
                                curPass,
                                newPass,
                                (threshold.toDoubleOrNull() ?: 0.65).coerceIn(0.5, 0.95),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("ذخیره تنظیمات") }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(RavandIcons.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("خروج از حساب مدیر (${session.apiUrl})")
            }
        }
    }
}
