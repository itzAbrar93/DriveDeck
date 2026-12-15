package com.drivedeck.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class BtStatus(
    val supported: Boolean,
    val enabled: Boolean,
    /** Name of a connected phone, when the system lets us know it. */
    val device: String?,
    val permission: Boolean,
)

/**
 * Bluetooth on/off and connected-device status, read from the platform. Head units
 * act as the A2DP *sink*; their profile classes are hidden, so the connected phone
 * is found from ACL broadcasts plus BluetoothDevice.isConnected() where allowed.
 */
object BluetoothRepo {
    internal val _status = MutableStateFlow(BtStatus(supported = true, enabled = false, device = null, permission = false))
    val status: StateFlow<BtStatus> = _status

    private var registered = false
    private val connected = linkedMapOf<String, String>() // address -> name

    fun hasPermission(ctx: Context) = Build.VERSION.SDK_INT < 31 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context, intent: Intent) {
            val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> dev?.let {
                    connected[it.address] = safeName(ctx, it) ?: it.address
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> dev?.let { connected.remove(it.address) }
                BluetoothAdapter.ACTION_STATE_CHANGED ->
                    if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_OFF) connected.clear()
            }
            refresh(ctx)
        }
    }

    fun start(ctx: Context) {
        val app = ctx.applicationContext
        if (!registered) {
            val f = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            ContextCompat.registerReceiver(app, receiver, f, ContextCompat.RECEIVER_EXPORTED)
            registered = true
        }
        refresh(app)
    }

    @SuppressLint("MissingPermission")
    fun refresh(ctx: Context) {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) { _status.value = BtStatus(false, false, null, true); return }
        val perm = hasPermission(ctx)
        val enabled = try { adapter.isEnabled } catch (_: SecurityException) { false }
        var name: String? = null
        if (enabled && perm) {
            name = connected.values.firstOrNull()
            if (name == null) {
                name = try {
                    adapter.bondedDevices.orEmpty().firstOrNull { isConnected(it) }?.let { safeName(ctx, it) }
                } catch (_: SecurityException) { null }
            }
        }
        _status.value = BtStatus(true, enabled, name, perm)
    }

    private fun isConnected(d: BluetoothDevice): Boolean = try {
        d.javaClass.getMethod("isConnected").invoke(d) as Boolean
    } catch (_: Throwable) { false }

    @SuppressLint("MissingPermission")
    private fun safeName(ctx: Context, d: BluetoothDevice): String? =
        if (!hasPermission(ctx)) null else try { d.name } catch (_: SecurityException) { null }
}
