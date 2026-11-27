package com.nexusai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object NexusApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
    private const val BASE = BuildConfig.API_BASE_URL
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun ask(message: String): String = post("/chat", JSONObject().put("message", message))
    suspend fun generate(kind: String, prompt: String): String =
        post("/generate/$kind", JSONObject().put("prompt", prompt))

    private suspend fun post(path: String, body: JSONObject): String = withContext(Dispatchers.IO) {
        if (BASE.contains("YOUR_BACKEND_URL")) {
            return@withContext "Backend not configured. Add your HTTPS API URL in app/build.gradle.kts, then implement $path on your server."
        }
        try {
            val request = Request.Builder().url(BASE.trimEnd('/') + path)
                .post(body.toString().toRequestBody(jsonType)).build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) "Server error ${response.code}: ${raw.take(300)}"
                else {
                    val json = JSONObject(raw)
                    json.optString("reply").ifBlank {
                        json.optString("message").ifBlank { json.optString("status", raw.take(1000)) }
                    }
                }
            }
        } catch (e: Exception) {
            "Could not reach NEXUS backend: ${e.localizedMessage ?: "network error"}"
        }
    }
}
