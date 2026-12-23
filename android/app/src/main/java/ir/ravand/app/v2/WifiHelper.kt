package ir.ravand.app.v2

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat

data class WifiInfoSnapshot(
    val connected: Boolean,
    val ssid: String,
    val bssid: String,
    val hasPermission: Boolean,
) {
    val isValid: Boolean
        get() = connected && (
            (ssid.isNotBlank() && ssid != "<unknown ssid>") ||
            (bssid.isNotBlank() && bssid != "02:00:00:00:00:00")
        )
}

object WifiHelper {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun normalizeSsid(raw: String?): String {
        if (raw == null) return ""
        var s = raw.trim()
        if (s.length >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length - 1)
        }
        return s.trim()
    }

    fun normalizeMac(raw: String?): String {
        if (raw == null) return ""
        val hex = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
        if (hex.length != 12) return raw.trim().uppercase()
        return hex.chunked(2).joinToString(":")
    }

    @Suppress("DEPRECATION")
    fun readCurrentWifi(context: Context): WifiInfoSnapshot {
        val hasPerm = hasLocationPermission(context)
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        if (!isWifi) {
            return WifiInfoSnapshot(false, "", "", hasPerm)
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        var ssid = ""
        var bssid = ""

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val transportInfo = caps?.transportInfo
            if (transportInfo is android.net.wifi.WifiInfo) {
                ssid = normalizeSsid(transportInfo.ssid)
                bssid = normalizeMac(transportInfo.bssid)
            }
        }

        if (ssid.isBlank() || ssid == "<unknown ssid>" || bssid.isBlank() || bssid == "02:00:00:00:00:00") {
            val info = wifiManager.connectionInfo
            if (info != null) {
                if (ssid.isBlank() || ssid == "<unknown ssid>") ssid = normalizeSsid(info.ssid)
                if (bssid.isBlank() || bssid == "02:00:00:00:00:00") bssid = normalizeMac(info.bssid)
            }
        }

        return WifiInfoSnapshot(
            connected = true,
            ssid = if (ssid == "<unknown ssid>") "" else ssid,
            bssid = if (bssid == "02:00:00:00:00:00") "" else bssid,
            hasPermission = hasPerm,
        )
    }

    fun matchesAny(current: WifiInfoSnapshot, allowed: List<RemoteNetwork>): RemoteNetwork? {
        if (!current.isValid || allowed.isEmpty()) return null
        val curSsid = normalizeSsid(current.ssid).lowercase()
        val curMac = normalizeMac(current.bssid)
        return allowed.firstOrNull { net ->
            val nSsid = normalizeSsid(net.ssid).lowercase()
            val nMac = normalizeMac(net.bssid)
            val macMatch = nMac.isNotBlank() && curMac.isNotBlank() && nMac == curMac
            val ssidMatch = nSsid.isNotBlank() && curSsid.isNotBlank() && nSsid == curSsid
            macMatch || ssidMatch
        }
    }
}
