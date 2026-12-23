package ir.ravand.app.v2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(override val message: String, val code: Int = 0) : Exception(message)

class ApiClient(private val session: SessionStore) {

    private fun normalizeBaseUrl(raw: String): String {
        var u = raw.trim().trimEnd('/')
        if (u.isBlank()) throw ApiException("آدرس سرور PHP وارد نشده است.")
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "https://$u"
        }
        if (!u.endsWith(".php")) {
            u = "$u/api.php"
        }
        return u
    }

    private suspend fun request(
        method: String,
        route: String,
        body: JSONObject? = null,
        query: Map<String, String> = emptyMap(),
        overrideBaseUrl: String? = null,
        auth: Boolean = true,
    ): JSONObject = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(overrideBaseUrl ?: session.apiUrl)
        val qs = buildString {
            append("?r=").append(URLEncoder.encode(route, "UTF-8"))
            query.forEach { (k, v) ->
                append("&").append(URLEncoder.encode(k, "UTF-8"))
                    .append("=").append(URLEncoder.encode(v, "UTF-8"))
            }
        }
        val url = URL(base + qs)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            if (auth && session.token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${session.token}")
            }
            if (body != null && (method == "POST" || method == "PUT")) {
                doOutput = true
            }
        }

        try {
            if (body != null && (method == "POST" || method == "PUT")) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) } ?: ""
            val json = runCatching { JSONObject(text) }.getOrNull()
                ?: throw ApiException("پاسخ نامعتبر از سرور (کد $code)", code)

            if (!json.optBoolean("ok", false)) {
                val msg = json.optString("message", "خطای سرور (کد $code)")
                throw ApiException(msg, code)
            }
            json
        } catch (e: ApiException) {
            throw e
        } catch (e: Exception) {
            throw ApiException("خطا در ارتباط با سرور: ${e.localizedMessage ?: "نامشخص"}")
        } finally {
            conn.disconnect()
        }
    }

    // ---------- سلامت و ورود ----------

    suspend fun health(apiUrl: String): Boolean {
        val res = request("GET", "health", overrideBaseUrl = apiUrl, auth = false)
        return res.optBoolean("ok", false)
    }

    suspend fun adminLogin(apiUrl: String, username: String, password: String): JSONObject {
        val body = JSONObject()
            .put("username", username.trim())
            .put("password", password)
            .put("device_name", android.os.Build.MODEL ?: "Admin Phone")
        val res = request("POST", "admin/login", body = body, overrideBaseUrl = apiUrl, auth = false)
        val data = res.getJSONObject("data")
        session.apiUrl = normalizeBaseUrl(apiUrl)
        session.token = data.getString("token")
        session.role = "admin"
        session.orgName = data.optString("org_name", "رَوَند")
        return data
    }

    suspend fun employeePair(apiUrl: String, pairToken: String): JSONObject {
        val body = JSONObject()
            .put("pair_token", pairToken.trim())
            .put("device_id", session.deviceId())
            .put("device_name", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim())
        val res = request("POST", "employee/pair", body = body, overrideBaseUrl = apiUrl, auth = false)
        val data = res.getJSONObject("data")
        val emp = data.getJSONObject("employee")
        session.apiUrl = normalizeBaseUrl(apiUrl)
        session.token = data.getString("token")
        session.role = "employee"
        session.employeeId = emp.getString("id")
        session.employeeName = "${emp.optString("name")} ${emp.optString("family")}".trim()
        return data
    }

    // ---------- مدیر ----------

    suspend fun adminDashboard(): AdminDashboardData {
        val data = request("GET", "admin/dashboard").getJSONObject("data")
        val s = data.getJSONObject("stats")
        val set = data.getJSONObject("settings")
        session.orgName = set.optString("org_name", "رَوَند")
        session.theme = set.optString("theme", "mint")
        session.font = set.optString("font", "arad")

        val emps = mutableListOf<RemoteEmployee>()
        val empArr = data.optJSONArray("employees") ?: JSONArray()
        for (i in 0 until empArr.length()) {
            val e = empArr.getJSONObject(i)
            emps.add(
                RemoteEmployee(
                    id = e.getString("id"),
                    name = e.optString("name"),
                    family = e.optString("family"),
                    username = e.optString("username"),
                    phone = e.optString("phone"),
                    national = e.optString("national"),
                    hourly = e.optInt("hourly", 0),
                    leaveLimit = e.optInt("leave_limit", 24),
                    status = e.optString("status", "خارج‌شده"),
                    initials = e.optString("initials", "؟"),
                    color = e.optString("color", "#DFF3EB"),
                    paired = e.optBoolean("paired", false),
                    deviceName = e.optString("device_name"),
                    pairToken = e.optString("pair_token"),
                    qrPayload = e.optString("qr_payload"),
                    hasFace = e.optBoolean("has_face", false),
                    hours = e.optDouble("hours", 0.0),
                    today = e.optDouble("today", 0.0),
                    overtime = e.optDouble("overtime", 0.0),
                    leaveDays = e.optInt("leave_days", 0),
                    missionDays = e.optInt("mission_days", 0),
                    lastCheckIn = e.optString("last_check_in", "").takeIf { it != "null" } ?: "",
                    lastCheckOut = e.optString("last_check_out", "").takeIf { it != "null" } ?: "",
                )
            )
        }

        val events = parseEvents(data.optJSONArray("recent_events"))

        return AdminDashboardData(
            stats = RemoteStats(
                total = s.optInt("total"),
                present = s.optInt("present"),
                workedHours = s.optDouble("worked_hours"),
                overtime = s.optDouble("overtime"),
                pendingLeaves = s.optInt("pending_leaves"),
                networksCount = s.optInt("networks_count"),
            ),
            settings = RemoteSettings(
                orgName = set.optString("org_name", "رَوَند"),
                workHoursPerDay = set.optDouble("work_hours_per_day", 8.0),
                theme = set.optString("theme", "mint"),
                font = set.optString("font", "arad"),
                adminUsername = set.optString("admin_username", "admin"),
                faceMatchThreshold = set.optDouble("face_match_threshold", 0.65),
            ),
            employees = emps,
            recentEvents = events,
            serverTime = data.optString("server_time"),
        )
    }

    suspend fun createEmployee(
        name: String, family: String, username: String, phone: String,
        national: String, hourly: Int, leaveLimit: Int,
    ): JSONObject {
        val body = JSONObject()
            .put("name", name).put("family", family).put("username", username)
            .put("phone", phone).put("national", national)
            .put("hourly", hourly).put("leave_limit", leaveLimit)
        return request("POST", "admin/employees", body = body).getJSONObject("data")
    }

    suspend fun updateEmployee(
        id: String, name: String, family: String, username: String, phone: String,
        national: String, hourly: Int, leaveLimit: Int,
    ) {
        val body = JSONObject()
            .put("name", name).put("family", family).put("username", username)
            .put("phone", phone).put("national", national)
            .put("hourly", hourly).put("leave_limit", leaveLimit)
        request("PUT", "admin/employees/$id", body = body)
    }

    suspend fun deleteEmployee(id: String) {
        request("DELETE", "admin/employees/$id")
    }

    suspend fun regenerateQr(id: String): String {
        val data = request("POST", "admin/employees/$id/qr").getJSONObject("data")
        return data.optString("qr_payload")
    }

    suspend fun toggleEmployeeActive(id: String): Boolean {
        val data = request("POST", "admin/employees/$id/toggle-active").getJSONObject("data")
        return data.optBoolean("is_active", true)
    }

    suspend fun autoCheckout(): Int {
        val data = request("POST", "admin/auto-checkout").getJSONObject("data")
        return data.optInt("closed_count", 0)
    }

    fun buildExportCsvUrl(startsOn: String, endsOn: String): String {
        val base = normalizeBaseUrl(session.apiUrl)
        return "$base?r=admin/export-csv&starts_on=${URLEncoder.encode(startsOn, "UTF-8")}&ends_on=${URLEncoder.encode(endsOn, "UTF-8")}&token=${URLEncoder.encode(session.token, "UTF-8")}"
    }

    suspend fun uploadEmployeeFace(id: String, imageBase64: String, descriptorJson: String) {
        val body = JSONObject()
            .put("image_base64", imageBase64)
            .put("descriptor", descriptorJson)
        request("POST", "admin/employees/$id/face", body = body)
    }

    suspend fun listNetworks(): List<RemoteNetwork> {
        val arr = request("GET", "admin/networks").optJSONArray("data") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RemoteNetwork(
                id = o.getString("id"),
                label = o.optString("label"),
                ssid = o.optString("ssid"),
                bssid = o.optString("bssid"),
            )
        }
    }

    suspend fun addNetwork(label: String, ssid: String, bssid: String) {
        val body = JSONObject().put("label", label).put("ssid", ssid).put("bssid", bssid)
        request("POST", "admin/networks", body = body)
    }

    suspend fun deleteNetwork(id: String) {
        request("DELETE", "admin/networks/$id")
    }

    suspend fun listEvents(employeeId: String = ""): List<RemoteEvent> {
        val q = if (employeeId.isNotBlank()) mapOf("employee_id" to employeeId) else emptyMap()
        val arr = request("GET", "admin/events", query = q).optJSONArray("data") ?: JSONArray()
        return parseEvents(arr)
    }

    suspend fun addManualAttendance(employeeId: String, kind: String, occurredAt: String, note: String) {
        val body = JSONObject()
            .put("employee_id", employeeId)
            .put("kind", kind)
            .put("occurred_at", occurredAt)
            .put("note", note)
        request("POST", "admin/attendance/manual", body = body)
    }

    suspend fun editEvent(id: String, kind: String, occurredAt: String, note: String) {
        val body = JSONObject()
            .put("kind", kind)
            .put("occurred_at", occurredAt)
            .put("note", note)
        request("PUT", "admin/events/$id", body = body)
    }

    suspend fun deleteEvent(id: String) {
        request("DELETE", "admin/events/$id")
    }

    suspend fun listAdminLeaveRequests(): List<RemoteLeaveRequest> {
        val arr = request("GET", "admin/leave-requests").optJSONArray("data") ?: JSONArray()
        return parseLeaves(arr)
    }

    suspend fun decideLeaveRequest(id: String, approved: Boolean, note: String) {
        val body = JSONObject()
            .put("decision", if (approved) "approved" else "rejected")
            .put("admin_note", note)
        request("POST", "admin/leave-requests/$id/decide", body = body)
    }

    suspend fun listPeriods(): List<RemotePeriod> {
        val arr = request("GET", "admin/periods").optJSONArray("data") ?: JSONArray()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RemotePeriod(o.getString("id"), o.optString("title"), o.optString("starts_on"), o.optString("ends_on"))
        }
    }

    suspend fun addPeriod(title: String, startsOn: String, endsOn: String) {
        val body = JSONObject().put("title", title).put("starts_on", startsOn).put("ends_on", endsOn)
        request("POST", "admin/periods", body = body)
    }

    suspend fun getPayroll(startsOn: String, endsOn: String): PayrollReport {
        val data = request("GET", "admin/payroll", query = mapOf("starts_on" to startsOn, "ends_on" to endsOn))
            .getJSONObject("data")
        val arr = data.optJSONArray("rows") ?: JSONArray()
        val rows = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PayrollRow(
                employeeId = o.getString("employee_id"),
                name = o.optString("name"),
                username = o.optString("username"),
                hourlyRate = o.optInt("hourly_rate"),
                workedHours = o.optDouble("worked_hours"),
                overtimeHours = o.optDouble("overtime_hours"),
                leaveDays = o.optInt("leave_days"),
                missionDays = o.optInt("mission_days"),
                daysPresent = o.optInt("days_present"),
                estimatedPay = o.optLong("estimated_pay"),
            )
        }
        return PayrollReport(
            startsOn = data.optString("starts_on", startsOn),
            endsOn = data.optString("ends_on", endsOn),
            workHoursPerDay = data.optDouble("work_hours_per_day", 8.0),
            rows = rows,
        )
    }

    suspend fun updateSettings(
        orgName: String, workHoursPerDay: Double, theme: String, font: String,
        adminUsername: String, currentPass: String, newPass: String, threshold: Double,
    ) {
        val body = JSONObject()
            .put("org_name", orgName)
            .put("work_hours_per_day", workHoursPerDay)
            .put("theme", theme)
            .put("font", font)
            .put("admin_username", adminUsername)
            .put("face_match_threshold", threshold)
            .put("current_admin_password", currentPass)
            .put("admin_password", newPass)
        request("PUT", "admin/settings", body = body)
    }

    // ---------- نیرو ----------

    suspend fun employeeDashboard(): EmployeeDashboardData {
        val data = request("GET", "employee/dashboard").getJSONObject("data")
        val emp = data.getJSONObject("employee")
        val st = data.getJSONObject("stats")
        val netsArr = data.optJSONArray("allowed_networks") ?: JSONArray()
        val nets = List(netsArr.length()) { i ->
            val o = netsArr.getJSONObject(i)
            RemoteNetwork(o.getString("id"), o.optString("label"), o.optString("ssid"), o.optString("bssid"))
        }
        return EmployeeDashboardData(
            id = emp.getString("id"),
            name = emp.optString("name"),
            family = emp.optString("family"),
            username = emp.optString("username"),
            status = emp.optString("status", "خارج‌شده"),
            initials = emp.optString("initials", "؟"),
            color = emp.optString("color", "#DFF3EB"),
            hasFace = emp.optBoolean("has_face", false),
            faceDescriptorJson = emp.optString("face_descriptor", ""),
            orgName = data.optString("org_name", "رَوَند"),
            faceMatchThreshold = data.optDouble("face_match_threshold", 0.65),
            workedHours = st.optDouble("worked_hours", 0.0),
            todayHours = st.optDouble("today_hours", 0.0),
            overtimeHours = st.optDouble("overtime_hours", 0.0),
            leaveDays = st.optInt("leave_days", 0),
            missionDays = st.optInt("mission_days", 0),
            isOpen = st.optBoolean("is_open", false),
            allowedNetworks = nets,
            events = parseEvents(data.optJSONArray("events")),
            leaveRequests = parseLeaves(data.optJSONArray("leave_requests")),
            serverTime = data.optString("server_time"),
        )
    }

    suspend fun submitEmployeeAttendance(
        kind: String, ssid: String, bssid: String,
        faceVerified: Boolean, faceScore: Double, selfieBase64: String,
    ): JSONObject {
        val body = JSONObject()
            .put("kind", kind)
            .put("wifi_ssid", ssid)
            .put("wifi_bssid", bssid)
            .put("face_verified", faceVerified)
            .put("face_score", faceScore)
            .put("selfie_base64", selfieBase64)
        return request("POST", "employee/attendance", body = body).getJSONObject("data")
    }

    suspend fun submitLeaveRequest(leaveDate: String, reason: String) {
        val body = JSONObject().put("leave_date", leaveDate).put("reason", reason)
        request("POST", "employee/leave-requests", body = body)
    }

    // ---------- پارسرها ----------

    private fun parseEvents(arr: JSONArray?): List<RemoteEvent> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val fullName = "${o.optString("first_name")} ${o.optString("last_name")}".trim()
            RemoteEvent(
                id = o.getString("id"),
                employeeId = o.optString("employee_id"),
                employeeName = fullName,
                kind = o.optString("kind"),
                occurredAt = o.optString("occurred_at"),
                source = o.optString("source", "admin"),
                wifiSsid = o.optString("wifi_ssid"),
                wifiBssid = o.optString("wifi_bssid"),
                faceVerified = o.optInt("face_verified", 0) == 1,
                faceScore = o.optDouble("face_score", 0.0),
                note = o.optString("note"),
            )
        }
    }

    private fun parseLeaves(arr: JSONArray?): List<RemoteLeaveRequest> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val fullName = "${o.optString("first_name")} ${o.optString("last_name")}".trim()
            RemoteLeaveRequest(
                id = o.getString("id"),
                employeeId = o.optString("employee_id"),
                employeeName = fullName,
                username = o.optString("username"),
                leaveDate = o.optString("leave_date"),
                reason = o.optString("reason"),
                status = o.optString("status", "pending"),
                adminNote = o.optString("admin_note"),
                createdAt = o.optString("created_at"),
            )
        }
    }
}
