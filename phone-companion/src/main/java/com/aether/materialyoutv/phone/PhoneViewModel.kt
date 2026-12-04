package com.aether.materialyoutv.phone

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aether.materialyoutv.phone.net.TvApi
import com.aether.materialyoutv.phone.net.TvApp
import com.aether.materialyoutv.phone.net.TvDevice
import com.aether.materialyoutv.phone.net.TvDiscovery
import com.aether.materialyoutv.phone.util.WallpaperPrep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * UI state is held in Compose snapshot state (not StateFlow) so list reordering during a drag
 * is applied in the same frame the reorderable library asks for it.
 */
class PhoneViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("companion", Context.MODE_PRIVATE)
    private val discovery = TvDiscovery(application)
    private val syncLock = Mutex()
    private var api: TvApi? = null

    var discovered by mutableStateOf<List<TvDevice>>(emptyList()); private set
    var connected by mutableStateOf<TvDevice?>(null); private set
    var connecting by mutableStateOf(false); private set

    var apps by mutableStateOf<List<TvApp>>(emptyList()); private set
    var favorites by mutableStateOf<List<TvApp>>(emptyList()); private set

    var photo by mutableStateOf<Uri?>(null); private set
    var busy by mutableStateOf<String?>(null); private set
    var message by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch { discovery.devices.collect { discovered = it } }
        discovery.start()

        // Try the TV from last time first; fall back to the discovery list if it's gone.
        val host = prefs.getString(KEY_HOST, null)
        if (host != null) {
            connect(
                TvDevice(
                    name = prefs.getString(KEY_NAME, host).orEmpty(),
                    host = host,
                    port = prefs.getInt(KEY_PORT, Constants.DEFAULT_PORT),
                ),
                silent = true,
            )
        }
    }

    // ------------------------------------------------------------------ connection

    fun connect(device: TvDevice, silent: Boolean = false) {
        if (connecting) return
        viewModelScope.launch {
            connecting = true
            try {
                val client = TvApi(device.baseUrl)
                client.status() // fail fast if unreachable
                val allApps = client.apps().sortedBy { it.label.lowercase() }
                val pinned = client.favorites()

                api = client
                apps = allApps
                favorites = pinned.mapNotNull { pkg -> allApps.firstOrNull { it.packageName == pkg } }
                connected = device
                discovery.stop()
                prefs.edit()
                    .putString(KEY_HOST, device.host)
                    .putString(KEY_NAME, device.name)
                    .putInt(KEY_PORT, device.port)
                    .apply()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silent) message = "Couldn’t reach ${device.name}: ${e.message}"
            } finally {
                connecting = false
            }
        }
    }

    /** Accepts "192.168.1.50" or "192.168.1.50:8080". */
    fun connectManual(input: String) {
        val text = input.trim().removePrefix("http://").trimEnd('/')
        if (text.isEmpty()) return
        val host = text.substringBefore(':')
        val port = text.substringAfter(':', "").toIntOrNull() ?: Constants.DEFAULT_PORT
        connect(TvDevice(name = host, host = host, port = port))
    }

    fun rescan() {
        discovery.stop()
        discovery.start()
    }

    fun disconnect() {
        api = null
        connected = null
        apps = emptyList()
        favorites = emptyList()
        prefs.edit().clear().apply()
        discovery.start()
    }

    fun iconUrl(packageName: String): String? = api?.iconUrl(packageName)

    // ------------------------------------------------------------------ wallpaper

    fun onPhotoPicked(uri: Uri) {
        photo = uri
    }

    fun uploadWallpaper() {
        val uri = photo ?: return
        val client = api ?: return
        viewModelScope.launch {
            busy = "Uploading wallpaper…"
            try {
                val jpeg = withContext(Dispatchers.Default) { WallpaperPrep.toJpeg(getApplication(), uri) }
                client.uploadWallpaper(jpeg)
                message = "Wallpaper sent to the TV"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Upload failed: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    // ------------------------------------------------------------------ favorites

    /** Called continuously while dragging; only touches local state. */
    fun moveFavorite(fromKey: Any, toKey: Any) {
        val list = favorites.toMutableList()
        val from = list.indexOfFirst { it.packageName == fromKey }
        val to = list.indexOfFirst { it.packageName == toKey }
        if (from < 0 || to < 0) return
        list.add(to, list.removeAt(from))
        favorites = list
    }

    fun addFavorite(app: TvApp) {
        if (favorites.any { it.packageName == app.packageName }) return
        favorites = favorites + app
        commitFavorites()
    }

    fun removeFavorite(app: TvApp) {
        favorites = favorites.filterNot { it.packageName == app.packageName }
        commitFavorites()
    }

    /** Pushes the current order to the TV (POST /favorites). */
    fun commitFavorites() {
        val client = api ?: return
        val order = favorites.map { it.packageName }
        viewModelScope.launch {
            syncLock.withLock {
                busy = "Syncing favorites…"
                try {
                    client.setFavorites(order)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = "Couldn’t sync favorites: ${e.message}"
                } finally {
                    busy = null
                }
            }
        }
    }

    fun launchOnTv(app: TvApp) {
        val client = api ?: return
        viewModelScope.launch {
            try {
                client.launch(app.packageName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Couldn’t open ${app.label}: ${e.message}"
            }
        }
    }

    fun consumeMessage() {
        message = null
    }

    override fun onCleared() {
        discovery.stop()
        super.onCleared()
    }

    private companion object {
        const val KEY_HOST = "host"
        const val KEY_NAME = "name"
        const val KEY_PORT = "port"
    }
}
