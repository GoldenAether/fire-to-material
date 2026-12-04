package com.aether.materialyoutv.phone.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import com.aether.materialyoutv.phone.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.Inet6Address

/** Finds Fire TVs advertising `_materialtv._tcp` on the local Wi-Fi via NsdManager. */
class TvDiscovery(context: Context) {

    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _devices = MutableStateFlow<List<TvDevice>>(emptyList())
    val devices: StateFlow<List<TvDevice>> = _devices.asStateFlow()

    private var listener: NsdManager.DiscoveryListener? = null

    // NsdManager can only resolve one service at a time, so resolves are queued.
    private val lock = Any()
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    fun start() {
        synchronized(lock) {
            if (listener != null) return
            _devices.value = emptyList()
            val discovery = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) {}

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (serviceInfo.serviceType.contains("_materialtv")) enqueue(serviceInfo)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    _devices.update { list -> list.filterNot { it.name == serviceInfo.serviceName } }
                }

                override fun onDiscoveryStopped(serviceType: String) {}

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.w(TAG, "Discovery failed to start: $errorCode")
                    synchronized(lock) { listener = null }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            listener = discovery
            runCatching { nsd.discoverServices(Constants.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discovery) }
                .onFailure { listener = null }
        }
    }

    fun stop() {
        synchronized(lock) {
            listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
            listener = null
            resolveQueue.clear()
            resolving = false
        }
    }

    private fun enqueue(info: NsdServiceInfo) {
        synchronized(lock) {
            resolveQueue.addLast(info)
            if (!resolving) resolveNext()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        synchronized(lock) {
            val next = resolveQueue.removeFirstOrNull()
            if (next == null) {
                resolving = false
                return
            }
            resolving = true
            nsd.resolveService(next, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.w(TAG, "Resolve failed: $errorCode")
                    synchronized(lock) { resolveNext() }
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    addDevice(serviceInfo)
                    synchronized(lock) { resolveNext() }
                }
            })
        }
    }

    @Suppress("DEPRECATION")
    private fun addDevice(info: NsdServiceInfo) {
        val address = info.host ?: return
        val raw = address.hostAddress ?: return
        val host = if (address is Inet6Address) "[${raw.substringBefore('%')}]" else raw
        val device = TvDevice(name = info.serviceName, host = host, port = info.port)
        _devices.update { list -> list.filterNot { it.name == device.name } + device }
    }

    private companion object {
        const val TAG = "TvDiscovery"
    }
}
