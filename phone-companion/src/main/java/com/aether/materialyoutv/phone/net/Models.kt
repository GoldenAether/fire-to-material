package com.aether.materialyoutv.phone.net

import kotlinx.serialization.Serializable

data class TvDevice(val name: String, val host: String, val port: Int) {
    val baseUrl: String get() = "http://$host:$port"
}

@Serializable
data class TvStatus(val name: String = "", val version: Int = 0, val appCount: Int = 0)

@Serializable
data class TvApp(val packageName: String, val label: String)

@Serializable
data class FavoritesBody(val packages: List<String>)
