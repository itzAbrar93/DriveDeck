package com.drivedeck.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class NetKind { WIFI, CELLULAR, OTHER, NONE }

/** Default-network type for the status bar, from ConnectivityManager. Registered once per process. */
object NetworkRepo {
    internal val _kind = MutableStateFlow(NetKind.NONE)
    val kind: StateFlow<NetKind> = _kind
    private var registered = false

    fun kindOf(caps: NetworkCapabilities?): NetKind = when {
        caps == null -> NetKind.NONE
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetKind.WIFI
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetKind.CELLULAR
        else -> NetKind.OTHER
    }

    fun start(ctx: Context) {
        if (registered) return
        val cm = ctx.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        _kind.value = runCatching { kindOf(cm.getNetworkCapabilities(cm.activeNetwork)) }.getOrDefault(NetKind.NONE)
        registered = runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { _kind.value = kindOf(caps) }
                override fun onLost(network: Network) { _kind.value = NetKind.NONE }
            })
        }.isSuccess
    }
}
