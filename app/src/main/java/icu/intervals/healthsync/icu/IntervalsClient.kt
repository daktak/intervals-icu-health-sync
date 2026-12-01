package icu.intervals.healthsync.icu

import icu.intervals.healthsync.model.WellnessEntry
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

sealed class UploadResult {
    data class Success(val dayCount: Int) : UploadResult()
    data class Failure(val code: Int, val body: String) : UploadResult()
}

class IntervalsClient(
    private val apiKey: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val httpClient: OkHttpClient = defaultClient(),
) {

    fun putWellnessBulk(entries: List<WellnessEntry>): UploadResult {
        require(entries.isNotEmpty()) { "entries must not be empty" }
        val payload = JSONArray(entries.map { it.toJson() }).toString()
        val request = Request.Builder()
            .url("$baseUrl/api/v1/athlete/0/wellness-bulk")
            .header("Authorization", Credentials.basic(API_USERNAME, apiKey))
            .put(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            return if (response.isSuccessful) {
                UploadResult.Success(entries.size)
            } else {
                UploadResult.Failure(response.code, responseBody.take(300))
            }
        }
    }

    /**
     * Reads existing wellness records for [oldest]..[newest] so callers can
     * avoid overwriting fields that intervals.icu already has. Returns a map
     * keyed by the record's `id` (ISO date).
     */
    fun getWellness(oldest: LocalDate, newest: LocalDate): Map<String, JSONObject> {
        val request = Request.Builder()
            .url("$baseUrl/api/v1/athlete/0/wellness?oldest=$oldest&newest=$newest")
            .header("Authorization", Credentials.basic(API_USERNAME, apiKey))
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("intervals.icu error ${response.code}: $responseBody")
            }
            val array = JSONArray(responseBody)
            val map = mutableMapOf<String, JSONObject>()
            for (i in 0 until array.length()) {
                val record = array.optJSONObject(i) ?: continue
                val id = record.optString("id", "")
                if (id.isNotEmpty()) {
                    map[id] = record
                }
            }
            map
        }
    }

    private companion object {
        const val DEFAULT_BASE_URL = "https://intervals.icu"
        const val API_USERNAME = "API_KEY"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
