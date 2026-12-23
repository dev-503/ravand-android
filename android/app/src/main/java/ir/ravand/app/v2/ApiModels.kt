package ir.ravand.app.v2

data class RemoteStats(
    val total: Int = 0,
    val present: Int = 0,
    val workedHours: Double = 0.0,
    val overtime: Double = 0.0,
    val pendingLeaves: Int = 0,
    val networksCount: Int = 0,
)

data class RemoteSettings(
    val orgName: String = "رَوَند",
    val workHoursPerDay: Double = 8.0,
    val theme: String = "mint",
    val font: String = "arad",
    val adminUsername: String = "admin",
    val faceMatchThreshold: Double = 0.65,
)

data class RemoteEmployee(
    val id: String,
    val name: String,
    val family: String,
    val username: String,
    val phone: String = "",
    val national: String = "",
    val hourly: Int = 0,
    val leaveLimit: Int = 24,
    val status: String = "خارج‌شده",
    val initials: String = "?",
    val color: String = "#DFF3EB",
    val paired: Boolean = false,
    val deviceName: String = "",
    val pairToken: String = "",
    val qrPayload: String = "",
    val hasFace: Boolean = false,
    val hours: Double = 0.0,
    val today: Double = 0.0,
    val overtime: Double = 0.0,
    val leaveDays: Int = 0,
    val missionDays: Int = 0,
    val lastCheckIn: String = "",
    val lastCheckOut: String = "",
) {
    val fullName: String get() = "$name $family".trim()
}

data class RemoteEvent(
    val id: String,
    val employeeId: String,
    val employeeName: String = "",
    val kind: String, // check_in | check_out | leave | mission
    val occurredAt: String,
    val source: String = "admin",
    val wifiSsid: String = "",
    val wifiBssid: String = "",
    val faceVerified: Boolean = false,
    val faceScore: Double = 0.0,
    val note: String = "",
)

data class RemoteNetwork(
    val id: String,
    val label: String,
    val ssid: String,
    val bssid: String,
)

data class RemoteLeaveRequest(
    val id: String,
    val employeeId: String,
    val employeeName: String = "",
    val username: String = "",
    val leaveDate: String,
    val reason: String,
    val status: String, // pending | approved | rejected
    val adminNote: String = "",
    val createdAt: String = "",
)

data class RemotePeriod(
    val id: String,
    val title: String,
    val startsOn: String,
    val endsOn: String,
)

data class PayrollRow(
    val employeeId: String,
    val name: String,
    val username: String,
    val hourlyRate: Int,
    val workedHours: Double,
    val overtimeHours: Double,
    val leaveDays: Int,
    val missionDays: Int,
    val daysPresent: Int,
    val estimatedPay: Long,
)

data class PayrollReport(
    val startsOn: String,
    val endsOn: String,
    val workHoursPerDay: Double,
    val rows: List<PayrollRow>,
)

data class AdminDashboardData(
    val stats: RemoteStats,
    val settings: RemoteSettings,
    val employees: List<RemoteEmployee>,
    val recentEvents: List<RemoteEvent>,
    val serverTime: String,
)

data class EmployeeDashboardData(
    val id: String,
    val name: String,
    val family: String,
    val username: String,
    val status: String,
    val initials: String,
    val color: String,
    val hasFace: Boolean,
    val faceDescriptorJson: String,
    val orgName: String,
    val faceMatchThreshold: Double,
    val workedHours: Double,
    val todayHours: Double,
    val overtimeHours: Double,
    val leaveDays: Int,
    val missionDays: Int,
    val isOpen: Boolean,
    val allowedNetworks: List<RemoteNetwork>,
    val events: List<RemoteEvent>,
    val leaveRequests: List<RemoteLeaveRequest>,
    val serverTime: String,
) {
    val fullName: String get() = "$name $family".trim()
}
