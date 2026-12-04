package com.aether.materialyoutv.phone.net

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Thin client for the Ktor server running on the TV. */
class TvApi(private val baseUrl: String) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun status(): TvStatus = get("/status") { json.decodeFromString(TvStatus.serializer(), it) }

    suspend fun apps(): List<TvApp> =
        get("/apps") { json.decodeFromString(ListSerializer(TvApp.serializer()), it) }

    suspend fun favorites(): List<String> =
        get("/favorites") { json.decodeFromString(FavoritesBody.serializer(), it).packages }

    suspend fun setFavorites(packages: List<String>) {
        val body = json.encodeToString(FavoritesBody.serializer(), FavoritesBody(packages))
            .toRequestBody(JSON)
        send(Request.Builder().url("$baseUrl/favorites").post(body).build())
    }

    suspend fun uploadWallpaper(jpeg: ByteArray) {
        send(Request.Builder().url("$baseUrl/wallpaper").post(jpeg.toRequestBody(JPEG)).build())
    }

    suspend fun launch(packageName: String) {
        val url = "$baseUrl/launch/${Uri.encode(packageName)}"
        send(Request.Builder().url(url).post(ByteArray(0).toRequestBody(null)).build())
    }

    fun iconUrl(packageName: String): String = "$baseUrl/apps/${Uri.encode(packageName)}/icon"

    // ------------------------------------------------------------------ plumbing

    private suspend fun <T> get(path: String, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$baseUrl$path").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("TV answered HTTP ${response.code}")
            parse(response.body?.string().orEmpty())
        }
    }

    private suspend fun send(request: Request) = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("TV answered HTTP ${response.code}")
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()
        val JPEG = "image/jpeg".toMediaType()

        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
