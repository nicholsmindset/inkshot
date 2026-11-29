package com.deenhustle.app.alarms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Wi-Fi identity for sound profiles (FR-09). Nothing here is stored or sent anywhere in plain text. */
object WifiNetwork {

    /**
     * Handle of the current Wi-Fi connection, or null when not on Wi-Fi. Works in the background with
     * no location permission: it identifies the connection, not the network's name.
     */
    fun activeWifiHandle(context: Context): Long? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(network) ?: return null
        return if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) network.networkHandle else null
    }

    fun hasLocationPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * The current SSID — only while the app is in the foreground and has "while using the app"
     * location (Android requires it to reveal Wi-Fi names). Null if not on Wi-Fi or not allowed.
     */
    suspend fun currentSsid(context: Context): String? {
        if (!hasLocationPermission(context)) return null
        if (activeWifiHandle(context) == null) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
            return withTimeoutOrNull(3_000) {
                suspendCancellableCoroutine { cont ->
                    val callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                            val ssid = (caps.transportInfo as? WifiInfo)?.ssid
                            if (cont.isActive) cont.resume(ssid)
                            runCatching { cm.unregisterNetworkCallback(this) }
                        }
                    }
                    cont.invokeOnCancellation { runCatching { cm.unregisterNetworkCallback(callback) } }
                    cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), callback)
                }
            }
        }
        @Suppress("DEPRECATION")
        return context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
    }
}
