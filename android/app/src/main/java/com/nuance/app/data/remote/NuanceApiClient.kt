package com.nuance.app.data.remote

import com.nuance.app.data.model.ApplyEvaluateRequest
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.FrameExtractRequest
import com.nuance.app.data.model.FrameExtractResponse
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnSessionRequest
import com.nuance.app.data.model.LearnSessionResponse
import com.nuance.app.data.model.LookupRequest
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.SyncRequest
import com.nuance.app.data.model.SyncResponse
import com.nuance.app.data.model.TtsRequest
import com.nuance.app.data.model.TtsResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class NuanceApiException(
    val statusCode: Int,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

@OptIn(ExperimentalSerializationApi::class)
class NuanceApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun checkHealth(baseUrl: String): HealthResponse =
        getJson(normalizeBaseUrl(baseUrl) + "/v1/health", token = null)

    suspend fun lookup(
        baseUrl: String,
        token: String,
        request: LookupRequest,
    ): LookupResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/lookup",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    suspend fun evaluateApply(
        baseUrl: String,
        token: String,
        request: ApplyEvaluateRequest,
    ): ApplyEvaluateResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/apply/evaluate",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    suspend fun generateLearnSession(
        baseUrl: String,
        token: String,
        request: LearnSessionRequest,
    ): LearnSessionResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/learn/session",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    suspend fun extractFrames(
        baseUrl: String,
        token: String,
        request: FrameExtractRequest,
    ): FrameExtractResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/frames/extract",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    suspend fun fetchTts(
        baseUrl: String,
        token: String,
        request: TtsRequest,
    ): TtsResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/tts",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    suspend fun downloadAudio(
        baseUrl: String,
        token: String,
        audioUrl: String,
    ): ByteArray = withContext(Dispatchers.IO) {
        val fullUrl = if (audioUrl.startsWith("http://") || audioUrl.startsWith("https://")) {
            audioUrl
        } else {
            normalizeBaseUrl(baseUrl) + "/" + audioUrl.trimStart('/')
        }
        val httpReq = Request.Builder()
            .url(fullUrl)
            .header("Authorization", "Bearer ${requireToken(token)}")
            .get()
            .build()
        try {
            client.newCall(httpReq).execute().use { response ->
                if (!response.isSuccessful) {
                    throw mapHttpError(response.code, response.body?.string().orEmpty())
                }
                response.body?.bytes() ?: throw NuanceApiException(response.code, "File audio rỗng.")
            }
        } catch (e: NuanceApiException) {
            throw e
        } catch (e: IOException) {
            throw NuanceApiException(-1, "Không thể kết nối mạng để tải audio.", e)
        }
    }

    suspend fun sync(
        baseUrl: String,
        token: String,
        request: SyncRequest,
    ): SyncResponse = postJson(
        url = normalizeBaseUrl(baseUrl) + "/v1/sync",
        token = requireToken(token),
        payload = json.encodeToString(request),
    )

    private suspend inline fun <reified T> getJson(
        url: String,
        token: String?,
    ): T = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).get()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        try {
            client.newCall(builder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw mapHttpError(response.code, raw)
                }
                json.decodeFromString<T>(raw)
            }
        } catch (e: NuanceApiException) {
            throw e
        } catch (e: IOException) {
            throw NuanceApiException(-1, "Không thể kết nối tới backend Nuance.", e)
        }
    }

    private suspend inline fun <reified T> postJson(
        url: String,
        token: String,
        payload: String,
    ): T = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw mapHttpError(response.code, raw)
                }
                json.decodeFromString<T>(raw)
            }
        } catch (e: NuanceApiException) {
            throw e
        } catch (e: IOException) {
            throw NuanceApiException(-1, "Mất kết nối mạng hoặc backend phản hồi chậm.", e)
        }
    }

    private fun requireToken(token: String): String {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            throw NuanceApiException(
                401,
                "Chưa nhập Personal Bearer Token. Vào tab Cài đặt để cấu hình.",
            )
        }
        return trimmed
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/')

    private fun mapHttpError(code: Int, body: String): NuanceApiException =
        when (code) {
            401 -> NuanceApiException(
                401,
                "Token không hợp lệ (401). Hãy kiểm tra lại Personal Bearer Token trong Cài đặt.",
            )
            400 -> NuanceApiException(400, "Dữ liệu gửi lên chưa hợp lệ (400).")
            404 -> NuanceApiException(404, "Không tìm thấy tài nguyên trên backend (404).")
            else -> NuanceApiException(
                code,
                "Lỗi server ($code): ${body.take(180).ifBlank { "Không rõ nguyên nhân" }}",
            )
        }
}
