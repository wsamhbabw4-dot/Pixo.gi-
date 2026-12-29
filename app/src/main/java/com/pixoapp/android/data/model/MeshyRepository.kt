package com.pixoapp.android.data.model

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.pixoapp.android.data.NetworkStatus
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class ModelKind(val label: String, private val promptPrefix: String) {
    PLACE("مكان", "أنشئ مجسماً ثلاثي الأبعاد لمشهد مكان مصغر، بتفاصيل واضحة وملائم للعرض في لعبة أو فيلم."),
    OBJECT("شيء", "أنشئ مجسماً ثلاثي الأبعاد واضحاً ومفصلاً للعنصر التالي."),
    SPIRIT("روح خيالية", "أنشئ شخصية خيالية شفافة/طيفية بأسلوب فني آمن، دون ادعاء أنها كائن حقيقي."),
    ;

    fun prompt(description: String): String = "$promptPrefix الوصف: ${description.trim()}"
}

class MeshyRepository(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = EncryptedSharedPreferences.create(
        appContext,
        "pixo_meshy",
        MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun saveApiKey(apiKey: String) {
        preferences.edit().putString(API_KEY, apiKey.trim()).apply()
    }

    fun loadApiKey(): String = preferences.getString(API_KEY, "").orEmpty()

    suspend fun generateModel(
        kind: ModelKind,
        description: String,
        onStatus: (String) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (!NetworkStatus.isConnected(appContext)) {
            throw IOException("إنشاء نماذج Meshy يحتاج اتصالاً بالإنترنت.")
        }
        val apiKey = loadApiKey()
        if (apiKey.isBlank()) throw IllegalArgumentException("أدخل مفتاح Meshy API واحفظه أولاً.")
        if (description.isBlank()) throw IllegalArgumentException("اكتب وصف النموذج ثلاثي الأبعاد.")
        val prompt = kind.prompt(description)
        if (prompt.length > MAX_PROMPT_LENGTH) {
            throw IllegalArgumentException("اختصر الوصف إلى $MAX_PROMPT_LENGTH حرفاً أو أقل.")
        }

        onStatus("جارٍ إرسال الوصف إلى Meshy…")
        val taskResponse = request(
            url = "$API_ROOT/text-to-3d",
            method = "POST",
            apiKey = apiKey,
            body = JSONObject()
                .put("mode", "preview")
                .put("prompt", prompt)
                .put("art_style", "realistic")
                .put("should_remesh", false)
                .put("enable_pbr", true)
                .toString(),
        )
        val taskId = JSONObject(taskResponse).optString("result")
        if (taskId.isBlank()) throw IOException("لم يُرجع Meshy رقم مهمة صالحاً.")

        repeat(MAX_POLL_ATTEMPTS) {
            delay(POLL_INTERVAL_MS)
            val task = JSONObject(
                request("$API_ROOT/text-to-3d/$taskId", "GET", apiKey, body = null),
            )
            val status = task.optString("status").uppercase()
            when (status) {
                "SUCCEEDED" -> {
                    val modelUrl = task.optJSONObject("model_urls")?.optString("glb").orEmpty()
                    if (modelUrl.isBlank()) throw IOException("اكتمل إنشاء النموذج لكن رابط GLB غير موجود.")
                    onStatus("اكتمل النموذج؛ جارٍ تنزيله…")
                    return@withContext downloadModel(modelUrl)
                }
                "FAILED", "EXPIRED" -> {
                    val details = task.optString("task_error")
                    throw IOException(
                        details.ifBlank { "تعذر على Meshy إنشاء النموذج ($status)." },
                    )
                }
                else -> onStatus("جارٍ إنشاء النموذج ثلاثي الأبعاد…")
            }
        }
        throw IOException("استغرق Meshy وقتاً أطول من المتوقع؛ تحقق من المهمة وحاول مجدداً.")
    }

    private fun request(url: String, method: String, apiKey: String, body: String?): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("رفض Meshy الطلب ($code): ${response.take(MAX_ERROR_CHARS)}")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadModel(modelUrl: String): File {
        val connection = openModelConnection(modelUrl)
        val destination = File(
            File(appContext.filesDir, "pixo_3d_models").apply {
                if (!exists() && !mkdirs()) throw IOException("تعذر إنشاء مجلد النماذج.")
            },
            "meshy-${System.currentTimeMillis()}.glb",
        )
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("تعذر تنزيل النموذج (HTTP $code).")
            val contentLength = connection.contentLength
            if (contentLength > ThreeDModelRepository.MAX_MODEL_BYTES) {
                throw IOException("حجم النموذج أكبر من حد 100 ميغابايت.")
            }
            connection.inputStream.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > ThreeDModelRepository.MAX_MODEL_BYTES) {
                            throw IOException("حجم النموذج أكبر من حد 100 ميغابايت.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            ThreeDModelRepository(appContext).ensureValidGlb(temporary)
            if (temporary.length() == 0L || !temporary.renameTo(destination)) {
                throw IOException("تعذر حفظ ملف النموذج المُنزّل.")
            }
            return destination
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    private fun openModelConnection(modelUrl: String): HttpURLConnection {
        var url = URL(modelUrl)
        repeat(MAX_DOWNLOAD_REDIRECTS + 1) {
            if (url.protocol != "https") throw IOException("رابط النموذج غير آمن.")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
            }
            val code = connection.responseCode
            if (code in REDIRECT_CODES) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("تعذر اتباع رابط تنزيل النموذج.")
                }
                url = URL(url, location)
            } else {
                return connection
            }
        }
        throw IOException("تجاوز رابط النموذج عدد التحويلات المسموح.")
    }

    companion object {
        private const val API_ROOT = "https://api.meshy.ai/openapi/v2"
        private const val API_KEY = "api_key"
        private const val MAX_PROMPT_LENGTH = 600
        private const val MAX_POLL_ATTEMPTS = 120
        private const val POLL_INTERVAL_MS = 10_000L
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val MAX_ERROR_CHARS = 1_000
        private const val MAX_DOWNLOAD_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
