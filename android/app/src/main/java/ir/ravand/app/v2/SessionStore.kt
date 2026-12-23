package ir.ravand.app.v2

import android.content.Context
import android.provider.Settings
import java.util.UUID

class SessionStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("ravand_v2_session", Context.MODE_PRIVATE)

    var apiUrl: String
        get() = prefs.getString("api_url", "") ?: ""
        set(value) = prefs.edit().putString("api_url", value.trim()).apply()

    var token: String
        get() = prefs.getString("token", "") ?: ""
        set(value) = prefs.edit().putString("token", value).apply()

    var role: String
        get() = prefs.getString("role", "") ?: ""
        set(value) = prefs.edit().putString("role", value).apply()

    var employeeId: String
        get() = prefs.getString("employee_id", "") ?: ""
        set(value) = prefs.edit().putString("employee_id", value).apply()

    var employeeName: String
        get() = prefs.getString("employee_name", "") ?: ""
        set(value) = prefs.edit().putString("employee_name", value).apply()

    var orgName: String
        get() = prefs.getString("org_name", "رَوَند") ?: "رَوَند"
        set(value) = prefs.edit().putString("org_name", value).apply()

    var theme: String
        get() = prefs.getString("theme", "mint") ?: "mint"
        set(value) = prefs.edit().putString("theme", value).apply()

    var font: String
        get() = prefs.getString("font", "arad") ?: "arad"
        set(value) = prefs.edit().putString("font", value).apply()

    fun deviceId(): String {
        val existing = prefs.getString("device_id", null)
        if (!existing.isNullOrBlank()) return existing
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        val id = if (!androidId.isNullOrBlank()) "and-$androidId" else UUID.randomUUID().toString()
        prefs.edit().putString("device_id", id).apply()
        return id
    }

    val isLoggedIn: Boolean
        get() = token.isNotBlank() && apiUrl.isNotBlank()

    fun clearAuth() {
        prefs.edit()
            .remove("token")
            .remove("role")
            .remove("employee_id")
            .remove("employee_name")
            .apply()
    }
}
